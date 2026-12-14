package com.capkarr.filemanager.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import com.capkarr.filemanager.BuildConfig
import com.capkarr.filemanager.IFileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

enum class ShizukuState(val label: String) {
    NOT_RUNNING("Shizuku not running"),
    NO_PERMISSION("Tap to grant Shizuku"),
    CONNECTING("Connecting…"),
    CONNECTED("Shizuku connected"),
    UNSUPPORTED("Shizuku too old"),
}

object ShizukuManager {
    private const val TAG = "CapKarrShizuku"
    private const val REQUEST_CODE = 4242

    private val _state = MutableStateFlow(ShizukuState.NOT_RUNNING)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    @Volatile
    var service: IFileService? = null
        private set

    private var initialized = false

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, FileService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("fileservice")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder != null && binder.pingBinder()) {
                service = IFileService.Stub.asInterface(binder)
                _state.value = ShizukuState.CONNECTED
            } else {
                service = null
                refresh()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            refresh()
        }
    }

    private val binderReceived = Shizuku.OnBinderReceivedListener { refresh() }
    private val binderDead = Shizuku.OnBinderDeadListener {
        service = null
        _state.value = ShizukuState.NOT_RUNNING
    }
    private val permissionResult =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == REQUEST_CODE) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) bind() else refresh()
            }
        }

    fun init() {
        if (initialized) return
        initialized = true
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        refresh()
    }

    fun refresh() {
        val newState = try {
            when {
                !Shizuku.pingBinder() -> ShizukuState.NOT_RUNNING
                Shizuku.isPreV11() -> ShizukuState.UNSUPPORTED
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED ->
                    ShizukuState.NO_PERMISSION
                service != null -> ShizukuState.CONNECTED
                else -> {
                    bind()
                    ShizukuState.CONNECTING
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Shizuku check failed", e)
            ShizukuState.NOT_RUNNING
        }
        _state.value = newState
    }

    /** Called when the user taps the Shizuku status card. */
    fun requestAccess() {
        try {
            if (!Shizuku.pingBinder()) {
                refresh()
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bind()
            } else if (!Shizuku.shouldShowRequestPermissionRationale()) {
                Shizuku.requestPermission(REQUEST_CODE)
            } else {
                // User chose "deny and don't ask again"; they must allow it inside Shizuku.
                _state.value = ShizukuState.NO_PERMISSION
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Permission request failed", e)
            refresh()
        }
    }

    private fun bind() {
        if (service != null) return
        try {
            _state.value = ShizukuState.CONNECTING
            Shizuku.bindUserService(serviceArgs, connection)
        } catch (e: Throwable) {
            Log.w(TAG, "bindUserService failed", e)
            _state.value = ShizukuState.NOT_RUNNING
        }
    }

    /** Runs a shell command as the Shizuku user. Returns null if not connected. */
    fun exec(command: String): String? = try {
        service?.exec(command)
    } catch (e: Throwable) {
        Log.w(TAG, "exec failed", e)
        null
    }
}
