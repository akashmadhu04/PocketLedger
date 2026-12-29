package com.pocketledger.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight inline Material-style 24dp vector icons.
 * Replaces material-icons-extended to save ~12 MB of APK size and allow clean builds.
 */
object AppIcons {
    private fun filled(name: String, block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private fun stroked(name: String, block: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    private fun ImageVector.Builder.strokePath(d: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = d
        )
    }

    val Add: ImageVector by lazy {
        stroked("Add") {
            strokePath {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(5f, 12f); lineTo(19f, 12f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        stroked("ArrowBack") {
            strokePath {
                moveTo(19f, 12f); lineTo(5f, 12f)
                moveTo(12f, 19f); lineTo(5f, 12f); lineTo(12f, 5f)
            }
        }
    }

    val ArrowDownward: ImageVector by lazy {
        stroked("ArrowDownward") {
            strokePath {
                moveTo(12f, 5f); lineTo(12f, 19f)
                moveTo(6f, 13f); lineTo(12f, 19f); lineTo(18f, 13f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        stroked("ChevronLeft") {
            strokePath {
                moveTo(15f, 6f); lineTo(9f, 12f); lineTo(15f, 18f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        stroked("ChevronRight") {
            strokePath {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }
    }

    val ExpandLess: ImageVector by lazy {
        stroked("ExpandLess") {
            strokePath {
                moveTo(6f, 15f); lineTo(12f, 9f); lineTo(18f, 15f)
            }
        }
    }

    val ExpandMore: ImageVector by lazy {
        stroked("ExpandMore") {
            strokePath {
                moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
            }
        }
    }

    val Check: ImageVector by lazy {
        stroked("Check") {
            strokePath {
                moveTo(5f, 13f); lineTo(9.5f, 17.5f); lineTo(19f, 7f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        stroked("CheckCircle") {
            strokePath {
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                close()
                moveTo(8.5f, 12.2f); lineTo(11f, 14.7f); lineTo(15.8f, 9.5f)
            }
        }
    }

    val WarningAmber: ImageVector by lazy {
        stroked("WarningAmber") {
            strokePath {
                moveTo(12f, 4f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
                moveTo(12f, 10f); lineTo(12f, 14f)
                moveTo(12f, 16.8f); lineTo(12f, 17.0f)
            }
        }
    }

    val Home: ImageVector by lazy {
        stroked("Home") {
            strokePath {
                moveTo(3f, 11f); lineTo(12f, 3.5f); lineTo(21f, 11f)
                moveTo(5.5f, 9.5f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 9.5f)
                moveTo(10f, 20f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 20f)
            }
        }
    }

    val Receipt: ImageVector by lazy {
        stroked("Receipt") {
            strokePath {
                moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f)
                lineTo(15f, 19f); lineTo(12f, 21f); lineTo(9f, 19f); lineTo(6f, 21f); close()
                moveTo(9f, 8f); lineTo(15f, 8f)
                moveTo(9f, 12f); lineTo(15f, 12f)
                moveTo(9f, 16f); lineTo(13f, 16f)
            }
        }
    }

    val ReceiptLong: ImageVector by lazy {
        stroked("ReceiptLong") {
            strokePath {
                moveTo(6f, 3f); lineTo(19f, 3f); lineTo(19f, 18f)
                curveTo(19f, 19.66f, 17.66f, 21f, 16f, 21f)
                lineTo(6f, 21f)
                curveTo(4.34f, 21f, 3f, 19.66f, 3f, 18f)
                lineTo(3f, 16f); lineTo(16f, 16f); lineTo(16f, 18f)
                moveTo(6f, 16f); lineTo(6f, 3f)
                moveTo(9f, 7f); lineTo(16f, 7f)
                moveTo(9f, 10.5f); lineTo(16f, 10.5f)
            }
        }
    }

    val Savings: ImageVector by lazy {
        stroked("Savings") {
            strokePath {
                moveTo(19f, 11f)
                curveTo(19f, 7.69f, 15.87f, 5f, 12f, 5f)
                curveTo(8.13f, 5f, 5f, 7.69f, 5f, 11f)
                curveTo(5f, 13.09f, 6.24f, 14.93f, 8.1f, 16f)
                lineTo(8.1f, 19f); lineTo(10.5f, 19f); lineTo(10.5f, 17.2f)
                lineTo(13.5f, 17.2f); lineTo(13.5f, 19f); lineTo(15.9f, 19f); lineTo(15.9f, 16f)
                curveTo(17.76f, 14.93f, 19f, 13.09f, 19f, 11f)
                close()
                moveTo(10f, 8.5f); lineTo(14f, 8.5f)
            }
        }
    }

    val Insights: ImageVector by lazy {
        stroked("Insights") {
            strokePath {
                moveTo(4f, 19f); lineTo(20f, 19f)
                moveTo(6f, 16f); lineTo(6f, 12f)
                moveTo(10.5f, 16f); lineTo(10.5f, 8f)
                moveTo(15f, 16f); lineTo(15f, 11f)
                moveTo(19f, 16f); lineTo(19f, 5f)
            }
        }
    }

    val TrendingUp: ImageVector by lazy {
        stroked("TrendingUp") {
            strokePath {
                moveTo(3f, 17f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(21f, 7f)
                moveTo(15.5f, 7f); lineTo(21f, 7f); lineTo(21f, 12.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        stroked("Lock") {
            strokePath {
                moveTo(6f, 11f); lineTo(18f, 11f); lineTo(19f, 12f); lineTo(19f, 20f)
                lineTo(18f, 21f); lineTo(6f, 21f); lineTo(5f, 20f); lineTo(5f, 12f); close()
                moveTo(8f, 11f); lineTo(8f, 8f)
                curveTo(8f, 5.79f, 9.79f, 4f, 12f, 4f)
                curveTo(14.21f, 4f, 16f, 5.79f, 16f, 8f)
                lineTo(16f, 11f)
                moveTo(12f, 15f); lineTo(12f, 17.5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        stroked("Search") {
            strokePath {
                moveTo(11f, 4f)
                curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                close()
                moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        stroked("Settings") {
            strokePath {
                moveTo(12f, 9f)
                curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
                curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
                curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
                curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
                close()
                moveTo(12f, 3f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.4f, 7.4f)
                moveTo(16.6f, 16.6f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.6f, 7.4f)
                moveTo(7.4f, 16.6f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val Inbox: ImageVector by lazy {
        stroked("Inbox") {
            strokePath {
                moveTo(5f, 4f); lineTo(19f, 4f); lineTo(21f, 13f); lineTo(21f, 19f)
                lineTo(19f, 20f); lineTo(5f, 20f); lineTo(3f, 19f); lineTo(3f, 13f); close()
                moveTo(3f, 13f); lineTo(8.5f, 13f); lineTo(10f, 15.5f)
                lineTo(14f, 15.5f); lineTo(15.5f, 13f); lineTo(21f, 13f)
            }
        }
    }

    val Visibility: ImageVector by lazy {
        stroked("Visibility") {
            strokePath {
                moveTo(2.5f, 12f)
                curveTo(5f, 7.5f, 8.2f, 5.5f, 12f, 5.5f)
                curveTo(15.8f, 5.5f, 19f, 7.5f, 21.5f, 12f)
                curveTo(19f, 16.5f, 15.8f, 18.5f, 12f, 18.5f)
                curveTo(8.2f, 18.5f, 5f, 16.5f, 2.5f, 12f)
                close()
                moveTo(12f, 9.2f)
                curveTo(13.55f, 9.2f, 14.8f, 10.45f, 14.8f, 12f)
                curveTo(14.8f, 13.55f, 13.55f, 14.8f, 12f, 14.8f)
                curveTo(10.45f, 14.8f, 9.2f, 13.55f, 9.2f, 12f)
                curveTo(9.2f, 10.45f, 10.45f, 9.2f, 12f, 9.2f)
                close()
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        stroked("VisibilityOff") {
            strokePath {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(9.8f, 5.8f)
                curveTo(10.5f, 5.6f, 11.2f, 5.5f, 12f, 5.5f)
                curveTo(15.8f, 5.5f, 19f, 7.5f, 21.5f, 12f)
                curveTo(20.6f, 13.6f, 19.5f, 15f, 18.2f, 16.1f)
                moveTo(14.2f, 18.2f)
                curveTo(13.5f, 18.4f, 12.8f, 18.5f, 12f, 18.5f)
                curveTo(8.2f, 18.5f, 5f, 16.5f, 2.5f, 12f)
                curveTo(3.6f, 10f, 5f, 8.4f, 6.7f, 7.2f)
            }
        }
    }

    val AccountBalanceWallet: ImageVector by lazy {
        stroked("AccountBalanceWallet") {
            strokePath {
                moveTo(4f, 6f); lineTo(19f, 6f); lineTo(20f, 7f); lineTo(20f, 18f)
                lineTo(19f, 19f); lineTo(4f, 19f); lineTo(3f, 18f); lineTo(3f, 7f); close()
                moveTo(14f, 10.5f); lineTo(20f, 10.5f); lineTo(20f, 14.5f); lineTo(14f, 14.5f); close()
                moveTo(16.5f, 12.5f); lineTo(16.8f, 12.5f)
            }
        }
    }

    val SwapHoriz: ImageVector by lazy {
        stroked("SwapHoriz") {
            strokePath {
                moveTo(4f, 9f); lineTo(20f, 9f)
                moveTo(16f, 5f); lineTo(20f, 9f); lineTo(16f, 13f)
                moveTo(20f, 15f); lineTo(4f, 15f)
                moveTo(8f, 11f); lineTo(4f, 15f); lineTo(8f, 19f)
            }
        }
    }

    val CallSplit: ImageVector by lazy {
        stroked("CallSplit") {
            strokePath {
                moveTo(12f, 20f); lineTo(12f, 12f); lineTo(6f, 6f)
                moveTo(12f, 12f); lineTo(18f, 6f)
                moveTo(6f, 10f); lineTo(6f, 6f); lineTo(10f, 6f)
                moveTo(14f, 6f); lineTo(18f, 6f); lineTo(18f, 10f)
            }
        }
    }

    val Bolt: ImageVector by lazy {
        stroked("Bolt") {
            strokePath {
                moveTo(13f, 2.5f); lineTo(5f, 13f); lineTo(11.5f, 13f)
                lineTo(10.5f, 21.5f); lineTo(19f, 10.5f); lineTo(12.5f, 10.5f); close()
            }
        }
    }

    val VerifiedUser: ImageVector by lazy {
        stroked("VerifiedUser") {
            strokePath {
                moveTo(12f, 3f); lineTo(19.5f, 6f); lineTo(19.5f, 11.5f)
                curveTo(19.5f, 16.2f, 16.2f, 19.6f, 12f, 21f)
                curveTo(7.8f, 19.6f, 4.5f, 16.2f, 4.5f, 11.5f)
                lineTo(4.5f, 6f); close()
                moveTo(8.8f, 12f); lineTo(11f, 14.3f); lineTo(15.4f, 9.6f)
            }
        }
    }

    val Dues: ImageVector by lazy {
        stroked("Dues") {
            strokePath {
                moveTo(4f, 9f); lineTo(19f, 9f)
                moveTo(15.5f, 5.5f); lineTo(19f, 9f); lineTo(15.5f, 12.5f)
                moveTo(20f, 15.5f); lineTo(5f, 15.5f)
                moveTo(8.5f, 12f); lineTo(5f, 15.5f); lineTo(8.5f, 19f)
            }
        }
    }

    val CreditCard: ImageVector by lazy {
        stroked("CreditCard") {
            strokePath {
                moveTo(3f, 6f); lineTo(21f, 6f); lineTo(21f, 18f); lineTo(3f, 18f); close()
                moveTo(3f, 10f); lineTo(21f, 10f)
                moveTo(7f, 14.5f); lineTo(11.5f, 14.5f)
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        stroked("Sparkle") {
            strokePath {
                moveTo(12f, 3f); lineTo(14.4f, 9.6f); lineTo(21f, 12f)
                lineTo(14.4f, 14.4f); lineTo(12f, 21f); lineTo(9.6f, 14.4f)
                lineTo(3f, 12f); lineTo(9.6f, 9.6f); close()
            }
        }
    }

    val Share: ImageVector by lazy {
        stroked("Share") {
            strokePath {
                moveTo(16f, 6f); lineTo(19f, 3f); lineTo(22f, 6f)
                moveTo(12f, 3f); lineTo(12f, 14.5f)
                moveTo(5f, 11f); lineTo(5f, 20f); lineTo(19f, 20f); lineTo(19f, 11f)
            }
        }
    }
}
