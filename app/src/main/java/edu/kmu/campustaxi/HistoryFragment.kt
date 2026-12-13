package edu.kmu.campustaxi

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.google.gson.Gson
import edu.kmu.campustaxi.databinding.DialogReceiptBinding
import edu.kmu.campustaxi.databinding.FragmentHistoryBinding
import edu.kmu.campustaxi.databinding.ItemHistoryBinding
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class HistoryFragment : Fragment() {
    private val model: BookingModel by activityViewModels()
    private val gson = Gson()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, saved: Bundle?): View =
        FragmentHistoryBinding.inflate(inflater, container, false).root

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentHistoryBinding.bind(view)
        val adapter = HistoryAdapter(::openRecord)
        b.historyList.layoutManager = LinearLayoutManager(requireContext())
        b.historyList.adapter = adapter
        b.startBooking.setOnClickListener { (requireActivity() as MainActivity).openBook() }

        var rows = emptyList<HistoryItem>()
        fun showTab() {
            val completed = b.tabs.selectedTabPosition == 0
            val items = rows.filter { (it.trip.status == "COMPLETED") == completed }
            adapter.submitList(items)
            b.emptyState.isVisible = items.isEmpty()
            b.historyList.isVisible = items.isNotEmpty()
            b.info.text = if (completed) getString(R.string.empty_trips) else getString(R.string.empty_other)
            b.emptyHint.text = if (completed) getString(R.string.empty_completed) else getString(R.string.empty_other_hint)
        }
        b.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) = showTab()
            override fun onTabUnselected(tab: TabLayout.Tab?) = Unit
            override fun onTabReselected(tab: TabLayout.Tab?) = Unit
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.history.collect { history ->
                    rows = history.map { row ->
                        HistoryItem(row, gson.fromJson(row.requestJson, Request::class.java),
                            gson.fromJson(row.tripJson, Trip::class.java))
                    }
                    showTab()
                }
            }
        }
    }

    private fun openRecord(item: HistoryItem) {
        val (row, request, trip) = item
        val completed = trip.status == "COMPLETED"
        val b = DialogReceiptBinding.inflate(layoutInflater)
        b.receiptTotal.isVisible = completed
        b.total.text = money(trip.fareWon)
        b.payment.text = if (row.paid) getString(R.string.payment_paid) else getString(R.string.payment_pending)
        b.receiptLocations.text = getString(R.string.route_locations,
            requireContext().placeName(request.pickup), requireContext().placeName(request.destination))
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.KOREA)
            .format(Date(row.savedAt))
        b.receiptDetails.text = buildString {
            append(getString(R.string.receipt_type,
                requireContext().tripStatus(trip.status), requireContext().rideName(request.rideId)))
            if (trip.note.isNotBlank()) append("\n").append(trip.note)
            append("\n").append(getString(R.string.date_saved, date))
            append("\n").append(getString(R.string.trip_reference, row.id))
            if (completed) append("\n\n").append(getString(R.string.simulation_only))
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (completed) getString(R.string.receipt_title) else getString(R.string.trip_record))
            .setView(b.root)
            .setNegativeButton(getString(R.string.close), null)
        if (completed && !row.paid) {
            dialog.setPositiveButton(getString(R.string.simulate_paid)) { _, _ -> model.pay(row, false) }
            dialog.setNeutralButton(getString(R.string.simulate_failure)) { _, _ ->
                model.pay(row, true)
                Toast.makeText(requireContext(), getString(R.string.receipt_failure), Toast.LENGTH_LONG).show()
            }
        }
        dialog.show()
    }
}

private data class HistoryItem(val row: HistoryRow, val request: Request, val trip: Trip)

private class HistoryAdapter(private val open: (HistoryItem) -> Unit) :
    ListAdapter<HistoryItem, HistoryAdapter.Holder>(object : DiffUtil.ItemCallback<HistoryItem>() {
        override fun areItemsTheSame(oldItem: HistoryItem, newItem: HistoryItem) =
            oldItem.row.id == newItem.row.id
        override fun areContentsTheSame(oldItem: HistoryItem, newItem: HistoryItem) = oldItem == newItem
    }) {
    class Holder(val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val b = holder.binding
        b.historyDate.text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.KOREA)
            .format(Date(item.row.savedAt))
        b.historyText.text = b.root.context.placeName(item.request.destination)
        val status = b.root.context.tripStatus(item.trip.status)
        b.historyStatus.text = if (item.row.paid) b.root.context.getString(R.string.history_paid, status) else status
        b.historyFare.isVisible = item.trip.status == "COMPLETED"
        b.historyFare.text = money(item.trip.fareWon)
        b.root.setOnClickListener { open(item) }
    }
}
