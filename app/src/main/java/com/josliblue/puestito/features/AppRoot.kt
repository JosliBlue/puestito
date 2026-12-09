package com.josliblue.puestito.features

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.josliblue.puestito.features.auth.LoginScreen

@Composable
fun AppRoot() {
    var isSignedIn by remember {
        mutableStateOf(FirebaseAuth.getInstance().currentUser != null)
    }

    if (isSignedIn) {
        MainScreen(
            onSignOut = {
                FirebaseAuth.getInstance().signOut()
                isSignedIn = false
            }
        )
    } else {
        LoginScreen(
            onSignInSuccess = {
                isSignedIn = true
            }
        )
    }
}