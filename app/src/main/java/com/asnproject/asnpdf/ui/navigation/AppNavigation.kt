package com.asnproject.asnpdf.ui.navigation

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.asnproject.asnpdf.ui.AppViewModel
import com.asnproject.asnpdf.ui.screens.CompressScreen
import com.asnproject.asnpdf.ui.screens.EditorScreen
import com.asnproject.asnpdf.ui.screens.HomeScreen
import com.asnproject.asnpdf.ui.screens.MergeScreen
import com.asnproject.asnpdf.ui.screens.MetadataScreen
import com.asnproject.asnpdf.ui.theme.Motion

private object Routes {
    const val HOME = "home"
    const val EDITOR = "editor"
    const val MERGE = "merge"
    const val COMPRESS = "compress"
    const val METADATA = "metadata"
}

/**
 * Navigasi hanya diproses saat layar aktif (RESUMED). Ketukan ganda atau ketukan saat transisi
 * berjalan diabaikan, sehingga tidak ada layar ganda di back stack dan beranda tidak ikut
 * terbuang oleh dua kali "kembali".
 */
private fun NavController.go(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    navigate(route) { launchSingleTop = true }
}

private fun NavController.back() {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    if (previousBackStackEntry != null) popBackStack()
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AppNavigation(app: AppViewModel) {
    val navController = rememberNavController()

    LaunchedEffect(app.incoming) {
        val uri = app.incoming ?: return@LaunchedEffect
        app.incoming = null
        app.handOff(uri)
        navController.navigate(Routes.EDITOR) {
            popUpTo(Routes.HOME)
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(Motion.BASE_MS, easing = Motion.EaseSoft)) },
        exitTransition = { fadeOut(tween(Motion.FAST_MS)) },
        popEnterTransition = { fadeIn(tween(Motion.BASE_MS, easing = Motion.EaseSoft)) },
        popExitTransition = { fadeOut(tween(Motion.FAST_MS)) }
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                // Hasil pemilih berkas tiba saat Activity baru STARTED (belum RESUMED), sehingga
                // NavController.go() akan menolaknya dan pengguna tertahan di beranda. Serahkan ke
                // jalur `incoming` (sama dengan Buka dengan / Bagikan) yang tidak memakai guard itu.
                onOpenPdf = { app.incoming = it },
                onMerge = { navController.go(Routes.MERGE) },
                onCompress = { navController.go(Routes.COMPRESS) },
                onMetadata = { navController.go(Routes.METADATA) }
            )
        }
        composable(Routes.EDITOR) {
            EditorScreen(
                app = app,
                transitionSettled = transition.currentState == EnterExitState.Visible,
                onBack = navController::back
            )
        }
        composable(Routes.MERGE) { MergeScreen(onBack = navController::back) }
        composable(Routes.COMPRESS) { CompressScreen(onBack = navController::back) }
        composable(Routes.METADATA) { MetadataScreen(onBack = navController::back) }
    }
}
