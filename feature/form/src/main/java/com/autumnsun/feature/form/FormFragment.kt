package com.autumnsun.feature.form

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.autumnsun.feature.form.databinding.FragmentFormBinding
import com.autumnsun.navigator.NavigationEvent
import com.autumnsun.navigator.NavigatorViewModel
import com.autumnsun.navigator.model.Address
import com.autumnsun.navigator.model.UserProfile
import com.autumnsun.serialization.toJson

/**
 * Gönderen taraf: formdan [UserProfile] kurar, JSON string'e çevirir ve navigator'a event gönderir.
 */
class FormFragment : Fragment(R.layout.fragment_form) {

    private val navigator: NavigatorViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentFormBinding.bind(view)

        binding.buttonSend.setOnClickListener {
            val profile = binding.readProfileOrNull() ?: return@setOnClickListener
            val profileJson = profile.toJson(UserProfile.serializer())
            Log.d(TAG, "Gönderilen JSON: $profileJson")
            navigator.navigate(NavigationEvent.OpenProfileDetail(profileJson))
        }

        binding.buttonTodos.setOnClickListener {
            navigator.navigate(NavigationEvent.OpenTodos)
        }
    }

    /** Form alanlarından [UserProfile] kurar. Zorunlu alanlar geçersizse hatayı gösterip null döner. */
    private fun FragmentFormBinding.readProfileOrNull(): UserProfile? {
        val fullName = inputFullName.text.toString().trim()
        val age = inputAge.text.toString().trim().toIntOrNull()?.takeIf { it in 1..150 }

        layoutFullName.error = if (fullName.isEmpty()) getString(R.string.form_error_full_name) else null
        layoutAge.error = if (age == null) getString(R.string.form_error_age) else null
        if (fullName.isEmpty() || age == null) return null

        return UserProfile(
            fullName = fullName,
            age = age,
            email = inputEmail.text.toString().trim(),
            address = Address(
                city = inputCity.text.toString().trim(),
                country = inputCountry.text.toString().trim(),
            ),
            interests = inputInterests.text.toString()
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() },
            isPremium = switchPremium.isChecked,
            createdAt = System.currentTimeMillis(),
        )
    }

    private companion object {
        const val TAG = "FormFragment"
    }
}
