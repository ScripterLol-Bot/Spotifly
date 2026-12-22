@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.ui

import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.material3.adaptive.Posture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.uikit.LocalUIViewController
import com.metrolist.shared.ui.navigation.LocalPlatformWindowPosture
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIEdgeInsets
import platform.UIKit.UIEdgeInsetsMake
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.additionalSafeAreaInsets
import platform.UIKit.statusBarManager
import kotlin.math.abs

class IosDisplayRect(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
)

interface IosDisplayRegionProvider {
    fun activeFoldFrames(view: UIView): List<IosDisplayRect>

    fun usesVerticalBars(view: UIView): Boolean
}

object IosDisplayRegions {
    internal var provider: IosDisplayRegionProvider? = null
        private set

    fun register(provider: IosDisplayRegionProvider) {
        this.provider = provider
    }
}

@Composable
internal fun IosDisplayRegionsHost(content: @Composable () -> Unit) {
    val controller = LocalUIViewController.current
    var foldFrames by remember { mutableStateOf(emptyList<Rect>()) }
    DisposableEffect(controller) {
        val root = controller.view
        val observer = displayRegionObserver(controller) { foldFrames = it }
        root.insertSubview(observer, atIndex = 0)
        NSLayoutConstraint.activateConstraints(
            listOf(
                observer.topAnchor.constraintEqualToAnchor(root.topAnchor),
                observer.bottomAnchor.constraintEqualToAnchor(root.bottomAnchor),
                observer.leadingAnchor.constraintEqualToAnchor(root.leadingAnchor),
                observer.trailingAnchor.constraintEqualToAnchor(root.trailingAnchor),
            ),
        )
        onDispose {
            observer.removeFromSuperview()
            controller.additionalSafeAreaInsets = NoInsets
        }
    }
    val scale = LocalDensity.current.density
    val posture = remember(foldFrames, scale) { foldFrames.takeIf { it.isNotEmpty() }?.let { foldPosture(it, scale) } }
    CompositionLocalProvider(LocalPlatformWindowPosture provides posture, content = content)
}

private fun foldPosture(
    frames: List<Rect>,
    scale: Float,
): Posture =
    Posture(
        isTabletop = frames.any { it.width > it.height },
        hingeList =
            frames.map { frame ->
                HingeInfo(
                    bounds = Rect(frame.left * scale, frame.top * scale, frame.right * scale, frame.bottom * scale),
                    isFlat = false,
                    isVertical = frame.height > frame.width,
                    isSeparating = true,
                    isOccluding = false,
                )
            },
    )

private fun displayRegionObserver(
    controller: UIViewController,
    onFoldsChanged: (List<Rect>) -> Unit,
): UIView =
    object : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
        private var negativeInsetsIgnored = false

        init {
            userInteractionEnabled = false
            translatesAutoresizingMaskIntoConstraints = false
        }

        private fun readFolds() {
            val frames =
                IosDisplayRegions.provider
                    ?.activeFoldFrames(this)
                    .orEmpty()
                    .map { Rect(it.x.toFloat(), it.y.toFloat(), (it.x + it.width).toFloat(), (it.y + it.height).toFloat()) }
            onFoldsChanged(frames)
        }

        private fun followStatusBar() {
            val usesSideColumn = !negativeInsetsIgnored && IosDisplayRegions.provider?.usesVerticalBars(this) == true
            val insets = (if (usesSideColumn) controller.cornerStatusBarInsets() else null) ?: NoInsets
            if (!controller.additionalSafeAreaInsets.sameAs(insets)) controller.additionalSafeAreaInsets = insets
        }

        override fun updateConstraints() {
            readFolds()
            super.updateConstraints()
        }

        override fun layoutSubviews() {
            super.layoutSubviews()
            readFolds()
            followStatusBar()
        }

        override fun safeAreaInsetsDidChange() {
            super.safeAreaInsetsDidChange()
            val appliedTop = controller.additionalSafeAreaInsets.useContents { top }
            val windowTop = window?.safeAreaInsets?.useContents { top }
            if (appliedTop < 0.0 &&
                windowTop != null &&
                safeAreaInsets.useContents { top } > maxOf(0.0, windowTop + appliedTop) + EDGE_TOLERANCE
            ) {
                negativeInsetsIgnored = true
            }
            followStatusBar()
        }
    }

private fun UIViewController.cornerStatusBarInsets(): CValue<UIEdgeInsets>? {
    val root = view
    val window = root.window ?: return null
    val scene = window.windowScene ?: return null
    val statusBarManager = scene.statusBarManager ?: return null
    val bounds = root.bounds.toRect()
    if (!root.convertRect(root.bounds, toView = null).toRect().matches(window.bounds.toRect())) return null
    val statusBar = root.convertRect(statusBarManager.statusBarFrame, fromCoordinateSpace = scene.coordinateSpace).toRect()
    if (statusBar.isEmpty || statusBar.top > EDGE_TOLERANCE || statusBar.width > bounds.width / 2) return null
    val onRight = statusBar.right >= bounds.right - EDGE_TOLERANCE
    val onLeft = statusBar.left <= bounds.left + EDGE_TOLERANCE
    if (onRight == onLeft) return null
    return window.safeAreaInsets.useContents {
        val topBand = minOf(top, statusBar.bottom.toDouble())
        if (topBand <= 0.0) return null
        UIEdgeInsetsMake(
            -topBand,
            if (onLeft) maxOf(0.0, statusBar.right - left) else 0.0,
            0.0,
            if (onRight) maxOf(0.0, bounds.right - statusBar.left - right) else 0.0,
        )
    }
}

private const val EDGE_TOLERANCE = 0.5

private val NoInsets = UIEdgeInsetsMake(0.0, 0.0, 0.0, 0.0)

private fun CValue<CGRect>.toRect(): Rect =
    useContents {
        Rect(origin.x.toFloat(), origin.y.toFloat(), (origin.x + size.width).toFloat(), (origin.y + size.height).toFloat())
    }

private fun Rect.matches(other: Rect): Boolean =
    abs(left - other.left) <= EDGE_TOLERANCE &&
        abs(top - other.top) <= EDGE_TOLERANCE &&
        abs(right - other.right) <= EDGE_TOLERANCE &&
        abs(bottom - other.bottom) <= EDGE_TOLERANCE

private fun CValue<UIEdgeInsets>.sameAs(other: CValue<UIEdgeInsets>): Boolean {
    val (top, left, bottom, right) = useContents { listOf(top, left, bottom, right) }
    return other.useContents {
        abs(this.top - top) < EDGE_TOLERANCE &&
            abs(this.left - left) < EDGE_TOLERANCE &&
            abs(this.bottom - bottom) < EDGE_TOLERANCE &&
            abs(this.right - right) < EDGE_TOLERANCE
    }
}
