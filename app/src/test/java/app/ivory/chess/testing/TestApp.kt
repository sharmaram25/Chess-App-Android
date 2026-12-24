package app.ivory.chess.testing

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import app.ivory.chess.IvoryApplication
import java.io.File
import java.nio.file.Files

/** Preferences held in memory; shared by every app built on the same [FakeDisk]. */
private class FakePreferences : SharedPreferences {
    private val values = HashMap<String, Any?>()

    override fun getAll(): Map<String, *> = HashMap(values)
    override fun contains(key: String) = key in values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? {
        val stored = values[key] as Set<*>? ?: return defValues
        return stored.map { it as String }.toSet()
    }
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = LinkedHashMap<String, Any?>()
        private var clear = false
        private fun put(key: String, value: Any?) = apply { changes[key] = value }
        override fun putString(key: String, value: String?) = put(key, value)
        override fun putStringSet(key: String, value: Set<String>?) = put(key, value)
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putLong(key: String, value: Long) = put(key, value)
        override fun putFloat(key: String, value: Float) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun remove(key: String) = put(key, null)
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            if (clear) values.clear()
            for ((k, v) in changes) if (v == null) values.remove(k) else values[k] = v
            return true
        }
        override fun apply() {
            commit()
        }
    }
}

/** What survives the app being closed. Build a second [app] on it to reopen the app. */
class FakeDisk {
    private val files = HashMap<String, FakePreferences>()
    private val cache: File by lazy { Files.createTempDirectory("ivory-test").toFile().apply { deleteOnExit() } }

    fun preferences(name: String): SharedPreferences = files.getOrPut(name) { FakePreferences() }

    /** The real application object, with this disk underneath. */
    fun app(): IvoryApplication {
        val app = IvoryApplication()
        val base = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = app
            override fun getSharedPreferences(name: String, mode: Int) = preferences(name)
            override fun getCacheDir(): File = cache
        }
        ContextWrapper::class.java.getDeclaredMethod("attachBaseContext", Context::class.java).apply { isAccessible = true }.invoke(app, base)
        return app
    }
}
