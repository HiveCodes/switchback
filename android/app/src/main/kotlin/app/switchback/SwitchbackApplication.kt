package app.switchback

import android.app.Application
import app.switchback.core.data.DataContainer

class SwitchbackApplication : Application() {
    val data: DataContainer by lazy { DataContainer(this) }
}
