package edu.kmu.campustaxi

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import edu.kmu.campustaxi.databinding.DialogBookingReviewBinding
import edu.kmu.campustaxi.databinding.FragmentBookBinding
import edu.kmu.campustaxi.databinding.SheetRideBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point

class BookFragment : Fragment() {
    private val model: BookingModel by activityViewModels()
    private var binding: FragmentBookBinding? = null
    private var map: MapLibreMap? = null
    private var lastMapState: Triple<Int, Int, List<Place>>? = null
    private var lastMessage: Int? = null
    private var displayedRequest: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, saved: Bundle?): View {
        val context = requireContext()
        MapLibre.getInstance(context)
        val b = FragmentBookBinding.inflate(inflater, container, false)
        binding = b
        b.mapView.onCreate(saved)
        b.mapView.getMapAsync { readyMap ->
            if (binding !== b) return@getMapAsync
            map = readyMap
            b.vehicleOverlay.setMap(readyMap)
            readyMap.setStyle(Style.Builder().fromJson(mapStyle)) { style ->
                if (binding !== b) return@setStyle
                readyMap.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(35.8527, 128.4790)).zoom(14.4).build()

                draw(model.state.value, style)
                renderVehicle(b, model.state.value.vehicleTracking())
            }
        }

        val draft = model.state.value.draft
        bindSpinner(b.pickup, draft.pickup) { position ->
            val current = model.state.value.draft
            if (position != current.pickup) model.change(current.copy(pickup = position))
        }
        bindSpinner(b.destination, draft.destination) { position ->
            val current = model.state.value.draft
            if (position != current.destination) model.change(current.copy(destination = position))
        }
        b.minus.setOnClickListener {
            val current = model.state.value.draft
            model.change(current.copy(passengers = (current.passengers - 1).coerceAtLeast(1)))
        }
        b.plus.setOnClickListener {
            val current = model.state.value.draft
            model.change(current.copy(passengers = (current.passengers + 1).coerceAtMost(4)))
        }
        b.ride.setOnClickListener { chooseRide() }
        b.preview.setOnClickListener { model.preview() }
        b.book.setOnClickListener {
            val state = model.state.value
            if (state.id == null) reviewBooking(state) else model.book()
        }
        b.cancel.setOnClickListener {
            val dialog = MaterialAlertDialogBuilder(context)
                .setTitle(getString(R.string.cancel_title))
                .setMessage(getString(R.string.cancel_message))
                .setNegativeButton(getString(R.string.keep_ride), null)
                .setPositiveButton(getString(R.string.request_cancellation)) { _, _ -> model.cancel() }
                .show()
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(context, R.color.campus_error))
        }
        b.again.setOnClickListener { model.newBooking() }
        return b.root
    }

    private fun bindSpinner(spinner: Spinner, selected: Int, onSelected: (Int) -> Unit) {
        spinner.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_item, Catalog.places.map { requireContext().placeName(it) }
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinner.setSelection(selected)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) =
                onSelected(position)
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = requireNotNull(binding)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { model.state.collect { render(b, it) } }
                launch {
                    model.state.map { it.vehicleTracking() }.distinctUntilChanged().collectLatest { tracking ->
                        while (renderVehicle(b, tracking)) delay(100)
                    }
                }
                launch { model.largeText.collect { b.status.textSize = if (it) 22f else 16f } }
            }
        }
    }

    private fun render(b: FragmentBookBinding, state: BookingState) {
        val draft = state.draft
        val trip = state.trip
        val pending = state.id != null
        val terminal = trip?.status in terminalStatuses
        val route = state.route
        val loadingRoute = state.busy && !pending && route == null && state.message == R.string.route_loading
        val submitting = state.busy && (pending || route != null)
        val noRoute = state.message == R.string.route_none
        val interrupted = state.message == R.string.booking_uncertain
        val canEdit = !pending && !state.busy
        b.journeyTitle.text = when (trip?.status) {
            "ASSIGNED", "ARRIVING" -> getString(
                if (trip.approach?.progressAt(System.currentTimeMillis())?.remainingSeconds == 0)
                    R.string.vehicle_at_pickup else R.string.ride_on_way
            )
            "IN_PROGRESS" -> getString(R.string.journey_in_progress)
            "COMPLETED" -> getString(R.string.arrived)
            "CANCELLED" -> getString(R.string.ride_cancelled_heading)
            "NO_DRIVERS" -> getString(R.string.no_drivers_heading)
            else -> when {
                pending -> getString(R.string.finding_ride)
                route != null || loadingRoute || noRoute -> getString(R.string.plan_journey)
                else -> getString(R.string.book_heading)
            }
        }
        b.journeySubtitle.text = if (pending || route != null || loadingRoute || noRoute)
            getString(R.string.classroom_demo) else getString(R.string.choose_stops_manually)
        if (b.pickup.selectedItemPosition != draft.pickup) b.pickup.setSelection(draft.pickup)
        if (b.destination.selectedItemPosition != draft.destination) b.destination.setSelection(draft.destination)
        if (pending && displayedRequest != state.id) {
            b.bookingScroll.post { if (binding === b) b.bookingScroll.scrollTo(0, 0) }
        }
        displayedRequest = state.id
        b.formFields.isVisible = !pending
        b.count.text = getString(R.string.passenger_count, draft.passengers)
        b.ride.text = getString(R.string.ride_selection, requireContext().rideName(rides[draft.ride].id))
        b.pickup.isEnabled = canEdit
        b.destination.isEnabled = canEdit
        b.minus.isEnabled = canEdit && draft.passengers > 1
        b.plus.isEnabled = canEdit && draft.passengers < 4
        b.ride.isEnabled = canEdit
        b.preview.isEnabled = canEdit
        b.preview.isVisible = !pending && route == null
        b.preview.text = when {
            loadingRoute -> getString(R.string.calculating_route)
            noRoute -> getString(R.string.try_preview_again)
            else -> getString(R.string.preview_route)
        }

        b.quoteCard.isVisible = route != null && !pending
        if (route != null) {
            b.quote.text = money(fare(rides[draft.ride].base, route.metres))
            b.quoteBody.text = getString(R.string.route_details, route.metres / 1000.0, route.seconds / 60)
        }
        b.statusCard.isVisible = pending || noRoute || loadingRoute || submitting ||
            state.message == R.string.route_failed
        b.statusCard.setBackgroundResource(when {
            noRoute || interrupted -> R.drawable.bg_campus_warning
            pending -> R.drawable.bg_campus_mint
            else -> R.drawable.bg_campus_field
        })
        b.statusTitle.text = when {
            loadingRoute -> getString(R.string.search_route)
            submitting && state.message == R.string.sending_cancellation -> getString(R.string.request_cancellation)
            submitting -> getString(R.string.sending_request)
            noRoute -> getString(R.string.no_route_heading)
            interrupted -> getString(R.string.connection_interrupted)
            trip?.status == "COMPLETED" -> getString(R.string.trip_complete)
            trip?.status == "CANCELLED" -> getString(R.string.cancellation_accepted)
            trip?.status == "NO_DRIVERS" -> getString(R.string.no_driver_available)
            trip?.status == "IN_PROGRESS" -> getString(R.string.trip_underway)
            trip?.status in setOf("ASSIGNED", "ARRIVING") -> getString(R.string.demo_driver)
            pending -> getString(R.string.request_received)
            else -> getString(R.string.route_unavailable)
        }
        b.status.text = when {
            loadingRoute -> getString(R.string.checking_stops)
            noRoute -> getString(R.string.try_different_stops)
            !pending -> getString(state.message)
            else -> buildString {
                append(getString(R.string.route_endpoints,
                    requireContext().placeName(Catalog.places[draft.pickup]),
                    requireContext().placeName(Catalog.places[draft.destination])))
                val waitingMessage = state.message == R.string.booking_submitted ||
                    state.message == R.string.booking_restored
                val cancellationMessage = state.message == R.string.cancel_submitted ||
                    state.message == R.string.cancel_uncertain
                val cancellationResolved = cancellationMessage && trip != null && !canCancel(trip.status)
                if ((trip == null || trip.status == "SEARCHING" || !waitingMessage) && !cancellationResolved) {
                    append("\n\n").append(getString(state.message))
                }
                if (!trip?.driver.isNullOrBlank()) append("\n").append(getString(R.string.driver_name, trip?.driver))
                if (!trip?.note.isNullOrBlank()) append("\n").append(trip?.note)
                append("\n\n").append(getString(R.string.request_id, state.id))
                val status = if (trip?.status == "ARRIVING" && trip.approach != null)
                    getString(R.string.trip_at_pickup) else requireContext().tripStatus(trip?.status)
                append("\n").append(getString(R.string.last_trip_status, status))
            }
        }
        b.progress.isVisible = loadingRoute || submitting
        b.book.text = if (pending) getString(R.string.retry_reconcile) else getString(R.string.review_booking)
        b.book.isVisible = !terminal && (pending || route != null)
        b.book.isEnabled = !state.busy
        b.cancel.isVisible = pending && canCancel(trip?.status ?: "SEARCHING")
        b.cancel.isEnabled = !state.busy
        b.again.isVisible = terminal
        b.again.isEnabled = !state.busy
        if (interrupted && lastMessage != state.message) {
            Snackbar.make(b.root, getString(R.string.saved_request_id), Snackbar.LENGTH_LONG)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.campus_ink))
                .setActionTextColor(ContextCompat.getColor(requireContext(), R.color.campus_gold))
                .setAction(getString(R.string.retry)) { model.book() }
                .show()
        }
        lastMessage = state.message
        draw(state)
    }

    private enum class VehicleLeg(val etaLabel: Int, val arrivalLabel: Int, val arrivalHeading: Int) {
        PICKUP(R.string.vehicle_eta_demo, R.string.vehicle_arrived_demo, R.string.vehicle_at_pickup),
        DESTINATION(R.string.vehicle_journey_eta_demo, R.string.vehicle_destination_demo, R.string.arrived)
    }

    private data class VehicleTracking(
        val schedule: VehicleTiming,
        val route: List<LatLng>,
        val leg: VehicleLeg,
        val completed: Boolean = false
    ) {
        fun locationAt(fraction: Double): LatLng {
            val segment = fraction * route.lastIndex
            val index = segment.toInt().coerceAtMost(route.lastIndex - 1)
            val start = route[index]
            val end = route[index + 1]
            val progress = segment - index
            return LatLng(
                start.latitude + (end.latitude - start.latitude) * progress,
                start.longitude + (end.longitude - start.longitude) * progress
            )
        }
    }

    private fun BookingState.vehicleTracking(): VehicleTracking? {
        val current = trip ?: return null
        val pickup = Catalog.places[draft.pickup]
        val start = LatLng(pickup.lat, pickup.lon)
        return when (current.status) {
            "ASSIGNED", "ARRIVING" -> {
                val schedule = current.approach ?: return null
                val origin = LatLng(pickup.lat + 0.0006, pickup.lon - 0.0042)
                val corner = LatLng(pickup.lat + 0.0006, pickup.lon - 0.0019)
                VehicleTracking(schedule, listOf(origin, corner, start), VehicleLeg.PICKUP)
            }
            "IN_PROGRESS", "COMPLETED" -> {
                val schedule = current.journey ?: return null
                val destination = Catalog.places[draft.destination]
                VehicleTracking(
                    schedule, listOf(start, LatLng(destination.lat, destination.lon)),
                    VehicleLeg.DESTINATION, completed = current.status == "COMPLETED"
                )
            }
            else -> null
        }
    }

    private fun renderVehicle(b: FragmentBookBinding, tracking: VehicleTracking?): Boolean {
        val progress = tracking?.schedule?.progressAt(System.currentTimeMillis())
        b.approachStatus.isVisible = progress != null
        if (progress == null) {
            b.vehicleOverlay.showVehicle(null, emptyList())
            return false
        }

        val moving = !tracking.completed && progress.remainingSeconds > 0
        val label = if (moving) getString(tracking.leg.etaLabel, progress.remainingSeconds)
            else getString(tracking.leg.arrivalLabel)
        if (b.approachStatus.text != label) b.approachStatus.text = label
        if (!moving) b.journeyTitle.setText(tracking.leg.arrivalHeading)

        val position = if (moving) tracking.locationAt(progress.fraction) else tracking.route.last()
        val pickupRoute = if (moving && tracking.leg == VehicleLeg.PICKUP) tracking.route else emptyList()
        b.vehicleOverlay.showVehicle(position, pickupRoute)
        return moving
    }

    private fun draw(state: BookingState, style: Style? = map?.style) {
        if (style == null) return
        val start = Catalog.places[state.draft.pickup]
        val end = Catalog.places[state.draft.destination]
        val points = state.route?.points ?: if (state.id != null && start != end) listOf(start, end) else emptyList()
        val mapState = Triple(state.draft.pickup, state.draft.destination, points)
        if (lastMapState == mapState) return
        lastMapState = mapState
        val stops = mutableListOf(stop(start, "pickup"))
        if (end != start) stops.add(stop(end, "destination"))
        style.getSourceAs<GeoJsonSource>("stops")?.setGeoJson(FeatureCollection.fromFeatures(stops))
        val source = style.getSourceAs<GeoJsonSource>("journey")
        when {
            points.size < 2 -> source?.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
            MapConfig.DEMO -> source?.setGeoJson(demoLine(points.first(), points.last()))
            else -> source?.setGeoJson(LineString.fromLngLats(points.map { Point.fromLngLat(it.lon, it.lat) }))
        }
    }

    private fun stop(place: Place, role: String): Feature =
        Feature.fromGeometry(Point.fromLngLat(place.lon, place.lat)).apply { addStringProperty("role", role) }

    private fun demoLine(start: Place, end: Place): MultiLineString {
        fun pointAt(fraction: Double) = Point.fromLngLat(
            start.lon + (end.lon - start.lon) * fraction,
            start.lat + (end.lat - start.lat) * fraction
        )
        val dashes = List(7) { index ->
            listOf(pointAt(index / 6.65), pointAt((index + 0.65) / 6.65))
        }
        return MultiLineString.fromLngLats(dashes)
    }

    private fun chooseRide() {
        val sheet = BottomSheetDialog(requireContext())
        val b = SheetRideBinding.inflate(layoutInflater)
        val draft = model.state.value.draft
        var selected = draft.ride
        b.rideSubtitle.text = getString(R.string.route_endpoints,
            requireContext().placeName(Catalog.places[draft.pickup]),
            requireContext().placeName(Catalog.places[draft.destination]))
        b.standard.text = getString(R.string.ride_option, getString(R.string.ride_standard), money(fare(rides[0].base, 1250)))
        b.large.text = getString(R.string.ride_option, getString(R.string.ride_large), money(fare(rides[1].base, 1250)))
        b.rideGroup.check(if (selected == 0) R.id.standard else R.id.large)
        b.rideGroup.setOnCheckedChangeListener { _, id -> selected = if (id == R.id.standard) 0 else 1 }
        b.confirmRide.setOnClickListener {
            if (selected != draft.ride) model.change(model.state.value.draft.copy(ride = selected))
            sheet.dismiss()
        }
        b.keepRide.setOnClickListener { sheet.dismiss() }
        sheet.setContentView(b.root)
        sheet.show()
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
    }

    private fun reviewBooking(state: BookingState) {
        val route = state.route ?: return
        val draft = state.draft
        val b = DialogBookingReviewBinding.inflate(layoutInflater)
        b.locations.text = getString(R.string.route_locations,
            requireContext().placeName(Catalog.places[draft.pickup]),
            requireContext().placeName(Catalog.places[draft.destination]))
        b.details.text = getString(R.string.review_details,
            requireContext().rideName(rides[draft.ride].id), draft.passengers, route.seconds / 60)
        b.fare.text = money(fare(rides[draft.ride].base, route.metres))
        MaterialAlertDialogBuilder(requireContext()).setTitle(getString(R.string.review_title))
            .setView(b.root)
            .setNegativeButton(getString(R.string.keep_editing), null)
            .setPositiveButton(getString(R.string.request_ride)) { _, _ -> model.book() }
            .show()
    }

    override fun onStart() { super.onStart(); binding?.mapView?.onStart() }
    override fun onResume() { super.onResume(); binding?.mapView?.onResume() }
    override fun onPause() { binding?.mapView?.onPause(); super.onPause() }
    override fun onStop() { binding?.mapView?.onStop(); super.onStop() }
    override fun onLowMemory() { super.onLowMemory(); binding?.mapView?.onLowMemory() }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        binding?.mapView?.onSaveInstanceState(out)
    }

    override fun onDestroyView() {
        binding?.vehicleOverlay?.setMap(null)
        binding?.mapView?.onDestroy()
        binding = null
        map = null
        lastMapState = null
        lastMessage = null
        super.onDestroyView()
    }

    private val mapStyle = """
        {
          "version": 8,
          "sources": {
            "osm": {"type":"raster","tiles":["${MapConfig.TILE}"],"tileSize":256,"attribution":"© OpenStreetMap 기여자"},
            "journey": {"type":"geojson","data":{"type":"FeatureCollection","features":[]}},
            "stops": {"type":"geojson","data":{"type":"FeatureCollection","features":[]}}
          },
          "layers": [
            {"id":"background","type":"background","paint":{"background-color":"#EDF1EA"}},
            {"id":"base","type":"raster","source":"osm"},
            {"id":"journey-border","type":"line","source":"journey","paint":{"line-color":"#FFFFFF","line-width":8}},
            {"id":"journey-line","type":"line","source":"journey","paint":{"line-color":"#38645C","line-width":4}},

            {"id":"stop-markers","type":"circle","source":"stops","paint":{
              "circle-radius":9,"circle-stroke-width":3,"circle-stroke-color":"#FFFFFF",
              "circle-color":["match",["get","role"],"pickup","#38645C","#E8C572"]
            }}
          ]
        }
    """.trimIndent()
}
