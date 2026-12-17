package com.autumnsun.feature.detail

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.autumnsun.feature.detail.databinding.FragmentDetailBinding
import com.autumnsun.navigator.NavigationEvent
import com.autumnsun.navigator.NavigatorViewModel
import com.autumnsun.navigator.model.UserProfile
import com.autumnsun.serialization.fromJsonOrNull
import java.text.DateFormat
import java.util.Date

/**
 * Alan taraf: arguments'taki JSON string'i [UserProfile]'a parse edip gösterir.
 */
class DetailFragment : Fragment(R.layout.fragment_detail) {

    private val navigator: NavigatorViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentDetailBinding.bind(view)

        val profileJson = requireArguments().getString(ARG_PROFILE_JSON).orEmpty()
        val profile = profileJson.fromJsonOrNull(UserProfile.serializer())

        binding.textRawJson.text = profileJson
        binding.cardProfile.isVisible = profile != null
        binding.textError.isVisible = profile == null
        if (profile != null) binding.bindProfile(profile)

        binding.buttonBack.setOnClickListener {
            navigator.navigate(NavigationEvent.Back)
        }
    }

    private fun FragmentDetailBinding.bindProfile(profile: UserProfile) {
        val empty = getString(R.string.detail_empty_value)
        textFullName.text = profile.fullName
        textAge.text = profile.age.toString()
        textEmail.text = profile.email.ifEmpty { empty }
        textAddress.text = listOf(profile.address.city, profile.address.country)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifEmpty { empty }
        textInterests.text = profile.interests.joinToString(", ").ifEmpty { empty }
        textPremium.setText(if (profile.isPremium) R.string.detail_yes else R.string.detail_no)
        textCreatedAt.text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(profile.createdAt))
    }

    companion object {
        private const val ARG_PROFILE_JSON = "arg_profile_json"

        /**
         * [profileJson] `profile.toJson(UserProfile.serializer())` çıktısıdır. Fragment arguments'ına yazıldığı için
         * rotasyon ve process death sonrasında FragmentManager tarafından geri yüklenir.
         */
        fun newInstance(profileJson: String): DetailFragment = DetailFragment().apply {
            arguments = Bundle().apply { putString(ARG_PROFILE_JSON, profileJson) }
        }
    }
}
