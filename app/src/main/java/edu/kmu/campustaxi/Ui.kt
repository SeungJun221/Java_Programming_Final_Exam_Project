package edu.kmu.campustaxi
import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.text.NumberFormat
import java.util.Locale
fun View.systemPadding() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
}
data class Field(val box: TextInputLayout, val edit: TextInputEditText)

fun money(won: Long): String = NumberFormat.getIntegerInstance(Locale.KOREA).format(won) + "원"

fun Context.placeName(place: Place): String = when (place.id) {
    "campus" -> getString(R.string.place_campus)
    "station" -> getString(R.string.place_station)
    else -> place.label
}

fun Context.placeName(label: String): String =
    Catalog.places.firstOrNull { it.label == label }?.let { placeName(it) } ?: label

fun Context.rideName(id: String): String = getString(when (id) {
    "standard" -> R.string.ride_standard
    "large" -> R.string.ride_large
    else -> R.string.ride_other
})

fun Context.tripStatus(status: String?): String = getString(when (status) {
    "SEARCHING" -> R.string.trip_searching
    "ASSIGNED" -> R.string.trip_assigned
    "ARRIVING" -> R.string.trip_arriving
    "IN_PROGRESS" -> R.string.trip_in_progress
    "COMPLETED" -> R.string.trip_completed
    "CANCELLED" -> R.string.trip_cancelled
    "NO_DRIVERS" -> R.string.trip_no_drivers
    else -> R.string.trip_not_received
})
