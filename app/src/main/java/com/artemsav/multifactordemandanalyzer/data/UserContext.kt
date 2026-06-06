package com.artemsav.multifactordemandanalyzer.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import java.io.File

object UserContext {

    private fun uid(): String =
        FirebaseAuth.getInstance().currentUser?.uid ?: "anonymous"

    fun dataDir(context: Context): File =
        File(context.filesDir, uid()).also { it.mkdirs() }

    fun cacheDir(context: Context): File =
        File(context.cacheDir, uid()).also { it.mkdirs() }
}