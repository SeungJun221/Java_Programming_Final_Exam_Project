package edu.kmu.campustaxi
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID
data class BookingState(val draft: Draft = Draft(), val route: Preview? = null,
    val busy: Boolean = false, val message: Int = R.string.booking_choose_stops,
    val id: String? = null, val request: Request? = null, val trip: Trip? = null)
class BookingModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val services = app as TaxiApp
    val uid = requireNotNull(services.auth.currentUser).uid
    private val dao = services.db.dao()
    private val gson = Gson()
    private val routes = Routes()
    private val _state = MutableStateFlow(BookingState(busy = true, draft =
        saved.get<String>("draft")?.let { gson.fromJson(it, Draft::class.java) } ?: Draft()))
    val state = _state.asStateFlow()
    val history = dao.history(uid).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val largeText = app.largeText().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    private var routeJob: Job? = null
    private var tripJob: Job? = null
    private var revision = 0
    init {
        viewModelScope.launch {
            val pending = dao.pending(uid)
            if (pending != null) {
                val request = gson.fromJson(pending.requestJson, Request::class.java)
                val savedTrip = dao.find(uid, pending.id)?.tripJson ?: pending.tripJson
                val lastTrip = savedTrip?.let { gson.fromJson(it, Trip::class.java) }
                _state.update { state ->
                    val draft = state.draft.copy(
                        pickup = Catalog.places.indexOfFirst { it.label == request.pickup }
                            .takeIf { it >= 0 } ?: state.draft.pickup,
                        destination = Catalog.places.indexOfFirst { it.label == request.destination }
                            .takeIf { it >= 0 } ?: state.draft.destination,
                        ride = rides.indexOfFirst { it.id == request.rideId }
                            .takeIf { it >= 0 } ?: state.draft.ride,
                        passengers = request.passengers
                    )
                    state.copy(
                        draft = draft, id = pending.id, request = request, trip = lastTrip,
                        message = if (lastTrip?.status in terminalStatuses) R.string.booking_open_history
                            else R.string.booking_restored
                    )
                }
                saved["draft"] = gson.toJson(_state.value.draft)
                watch(pending.id)
            }
            _state.update { it.copy(busy=false) }
        }
    }
    fun change(draft: Draft) {
        if (_state.value.id != null || (_state.value.busy && routeJob?.isActive != true)) return
        routeJob?.cancel(); revision++
        saved["draft"] = gson.toJson(draft)
        _state.update { it.copy(draft=draft, busy=false, route=null, message=R.string.booking_draft_changed) }
    }
    fun preview() {
        if (_state.value.id != null) return
        routeJob?.cancel(); val expected = ++revision
        val draft = _state.value.draft
        routeJob = viewModelScope.launch {
            _state.update { it.copy(busy=true, route=null, message=R.string.route_loading) }
            try {
                val route = routes.preview(Catalog.places[draft.pickup], Catalog.places[draft.destination])
                if (expected == revision) _state.update { it.copy(busy=false, route=route,
                    message=if (route == null) R.string.route_none else R.string.route_ready) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { if (expected == revision) _state.update { it.copy(busy=false, message=R.string.route_failed) } }
        }
    }
    override fun onCleared() { routeJob?.cancel(); tripJob?.cancel(); super.onCleared() }
    fun book() {
        val current = _state.value
        if (current.busy || current.trip?.status in terminalStatuses ||
            (current.id == null && current.route == null)) return
        viewModelScope.launch {
            _state.update { it.copy(busy=true) }
            try {
                val d = current.draft
                val from = Catalog.places[d.pickup]; val to = Catalog.places[d.destination]
                val id = current.id ?: UUID.randomUUID().toString()
                val req = current.request ?: Request(from.label, to.label, rides[d.ride].id,
                    d.passengers, from.lat, from.lon, to.lat, to.lon)
                if (current.id == null) dao.savePending(Pending(uid, id, gson.toJson(req)))
                _state.update { it.copy(id=id, request=req) }
                services.cloud.submit(uid, id, req)
                _state.update { it.copy(message=R.string.booking_submitted) }
                watch(id)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(message=R.string.booking_uncertain) } }
            finally { _state.update { it.copy(busy=false) } }
        }
    }
    private fun watch(id: String) {
        tripJob?.cancel()
        tripJob = viewModelScope.launch {
            try {
                services.cloud.observe(uid, id).collect { trip ->
                    val current = _state.value
                    if (current.id != id || trip == null || current.trip?.status in terminalStatuses) {
                        return@collect
                    }
                    if (trip.status in terminalStatuses) {
                        val req = requireNotNull(current.request)
                        val old = dao.find(uid, id)
                        dao.save(HistoryRow(uid, id, gson.toJson(req), gson.toJson(trip),
                            old?.paid ?: false, old?.savedAt ?: System.currentTimeMillis()))
                        _state.update { it.copy(trip = trip, message = R.string.booking_open_history) }
                    } else {
                        dao.cacheTrip(uid, id, gson.toJson(trip))
                        _state.update { it.copy(trip = trip) }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(message=R.string.booking_status_unavailable) } }
        }
    }
    fun cancel() {
        val s = _state.value
        val id = s.id ?: return
        if (s.busy || !canCancel(s.trip?.status ?: "SEARCHING")) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, message = R.string.sending_cancellation) }
            try {
                services.cloud.cancel(uid, id)
                _state.update { it.copy(message=R.string.cancel_submitted) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(message=R.string.cancel_uncertain) } }
            finally { _state.update { it.copy(busy=false) } }
        }
    }
    fun newBooking() {
        if (_state.value.trip?.status !in terminalStatuses || _state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try {
                dao.clearPending(uid)
                tripJob?.cancel()
                _state.value = BookingState(draft = _state.value.draft)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, message = R.string.booking_clear_failed) }
            }
        }
    }
    fun pay(row: HistoryRow, fail: Boolean) {
        if (gson.fromJson(row.tripJson, Trip::class.java).status != "COMPLETED" || row.paid) return
        viewModelScope.launch {
            if (!fail) dao.pay(uid, row.id)
            val message = if (fail) R.string.payment_failure_status else R.string.payment_paid_status
            _state.update { if (it.id == row.id) it.copy(message = message) else it }
        }
    }
    fun large(enabled: Boolean) { viewModelScope.launch { services.saveLargeText(enabled) } }
}
