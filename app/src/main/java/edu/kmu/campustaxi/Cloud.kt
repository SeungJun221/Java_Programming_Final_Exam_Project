package edu.kmu.campustaxi
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import retrofit2.Retrofit
import retrofit2.HttpException
import retrofit2.Response
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import retrofit2.http.Query
import java.io.IOException
interface BookingApi {
    @GET("cancellationRequests/{uid}/{id}.json")
    suspend fun cancellation(@Path("uid") uid: String, @Path("id") id: String,
        @Query("auth") token: String, @Query("ns") namespace: String): Response<Map<String, String>>
    @PUT("cancellationRequests/{uid}/{id}.json")
    suspend fun requestCancellation(@Path("uid") uid: String, @Path("id") id: String,
        @Query("auth") token: String, @Query("ns") namespace: String,
        @Body body: Map<String, String>): Map<String, String>
    @GET("trips/{uid}/{id}.json")
    suspend fun trip(@Path("uid") uid: String, @Path("id") id: String,
        @Query("auth") token: String, @Query("ns") namespace: String): Response<Trip>
    @PUT("bookingRequests/{uid}/{id}.json")
    suspend fun create(@Path("uid") uid: String, @Path("id") id: String,
        @Query("auth") token: String, @Query("ns") namespace: String?, @Body body: Request): Request
    @GET("bookingRequests/{uid}/{id}.json")
    suspend fun read(@Path("uid") uid: String, @Path("id") id: String,
        @Query("auth") token: String, @Query("ns") namespace: String?): Response<Request>
}
class Cloud(
    private val auth: FirebaseAuth,
    private val database: FirebaseDatabase,
    url: String,
    private val namespace: String? = null
) {
    private val api = Retrofit.Builder().baseUrl(url.trimEnd('/') + "/")
        .addConverterFactory(GsonConverterFactory.create()).build().create(BookingApi::class.java)
    private suspend fun token(uid: String): String {
        val user = requireNotNull(auth.currentUser) { "Sign in again" }
        check(user.uid == uid) { "Account changed" }
        return requireNotNull(user.getIdToken(false).await().token)
    }
    suspend fun submit(uid: String, id: String, request: Request) {
        val token = token(uid)
        // Every retry reads this stable ID first; no alternative ID on uncertainty.
        val response = api.read(uid, id, token, namespace)
        if (!response.isSuccessful) throw HttpException(response)
        val existing = response.body()
        if (existing != null) {
            check(existing == request) { "Request ID conflicts with stored data" }
            return
        }
        api.create(uid, id, token, namespace, request)
    }
    fun observe(uid: String, id: String): Flow<Trip?> {
        val demoNamespace = namespace
        return if (demoNamespace == null) observeDatabase(uid, id) else observeDemo(uid, id, demoNamespace)
    }

    private fun observeDemo(uid: String, id: String, demoNamespace: String): Flow<Trip?> = flow {
        while (true) {
            val response = api.trip(uid, id, token(uid), demoNamespace)
            if (!response.isSuccessful) throw HttpException(response)
            val trip = checkedTrip(response.body())
            emit(trip)
            if (trip?.status in terminalStatuses) break
            delay(600)
        }
    }.retryWhen { cause, _ ->
        val retry = cause is IOException || (cause is HttpException && cause.code() in 500..599)
        if (retry) delay(1000)
        retry
    }.distinctUntilChanged()

    private fun observeDatabase(uid: String, id: String): Flow<Trip?> = callbackFlow {
        val ref = database.getReference("trips").child(uid).child(id)
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                try {
                    trySend(checkedTrip(s.getValue(Trip::class.java)))
                } catch (e: Exception) { close(e) }
            }
            override fun onCancelled(e: DatabaseError) { close(e.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
    private fun checkedTrip(trip: Trip?): Trip? {
        if (trip != null) {
            require(trip.status in statuses)
            require(trip.fareWon in 0..1000000)
        }
        return trip
    }

    suspend fun cancel(uid: String, id: String) {
        val token = token(uid)
        val request = mapOf("reason" to "Passenger requested cancellation")
        if (namespace != null) {
            // Local WebSocket connections can stall after the emulator goes offline.
            // Reconcile the original request ID over the same REST path as local bookings.
            val existing = api.cancellation(uid, id, token, namespace)
            if (!existing.isSuccessful) throw HttpException(existing)
            if (existing.body() == null) api.requestCancellation(uid, id, token, namespace, request)
            return
        }
        val ref = database.getReference("cancellationRequests").child(uid).child(id)
        val existing = ref.get().await()
        if (!existing.exists()) ref.setValue(request).await()
    }
}
