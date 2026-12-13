package edu.kmu.campustaxi
import edu.kmu.campustaxi.databinding.FragmentAccountBinding
import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.launch
class AccountFragment:Fragment() {
    private val model:BookingModel by activityViewModels()
    private var render:((Boolean)->Unit)?=null
    override fun onCreateView(i:LayoutInflater,c:ViewGroup?,s:Bundle?):View {
        val app=requireActivity().application as TaxiApp
        val b=FragmentAccountBinding.inflate(i,c,false)
        b.email.text=app.auth.currentUser?.email ?: getString(R.string.signed_out)
        b.uid.text=getString(R.string.account_id, model.uid)
        val large=b.largeText
        val sample=b.sample
        render={on->large.isChecked=on;sample.textSize=if(on) 22f else 16f}
        large.setOnCheckedChangeListener { _, on ->
            if (on != model.largeText.value) model.large(on)
        }
        b.signOut.setOnClickListener { app.auth.signOut() }
        return b.root
    }
    override fun onViewCreated(v:View,s:Bundle?) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.largeText.collect { render?.invoke(it) }
            }
        }
    }
    override fun onDestroyView(){render=null;super.onDestroyView()}
}
