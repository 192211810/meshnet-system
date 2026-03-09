package com.simats.meshnetdisaster.ui.onboarding

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.simats.meshnetdisaster.R

class OnboardingFragment : Fragment(R.layout.fragment_onboarding) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<View>(R.id.btnGetStarted).setOnClickListener {
            // ✅ ProfileSetupFragment was deleted, so go directly to Home
            findNavController().navigate(R.id.action_onboardingFragment_to_homeFragment)
        }
    }
}