package echo.music.iad1tya.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.extensions.toEnum
import echo.music.iad1tya.utils.SecureSecrets
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun <T> rememberPreference(
  key: Preferences.Key<T>,
  defaultValue: T,
): MutableState<T> {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val state =
    remember(key) {
        context.dataStore.data
          .map { prefs ->
            val value =
              try {
                val raw = prefs[key]
                if (key == InnerTubeCookieKey && raw is String) {
                  SecureSecrets.decode(raw)
                } else {
                  @Suppress("UNCHECKED_CAST") (raw as? T)
                }
              } catch (e: Exception) {
                null
              }
            if (
              value != null &&
                defaultValue != null &&
                (defaultValue !is Set<*>) &&
                value::class != defaultValue::class
            ) {
              defaultValue
            } else {
              (value ?: defaultValue) as T
            }
          }
          .distinctUntilChanged()
      }
      .collectAsState(initial = defaultValue)

  return remember(key) {
    object : MutableState<T> {
      override var value: T
        get() = state.value
        set(value) {
          coroutineScope.launch {
            context.dataStore.edit {
              @Suppress("UNCHECKED_CAST")
              val stored =
                if (key == InnerTubeCookieKey && value is String) {
                  SecureSecrets.encode(value)
                } else {
                  value
                }
              it[key] = stored as T
            }
          }
        }

      override fun component1() = value

      override fun component2(): (T) -> Unit = { value = it }
    }
  }
}

@Composable
inline fun <reified T : Enum<T>> rememberEnumPreference(
  key: Preferences.Key<String>,
  defaultValue: T,
): MutableState<T> {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val state =
    remember(key) {
        context.dataStore.data
          .map { prefs ->
            val value =
              try {
                prefs[key]
              } catch (e: Exception) {
                null
              }
            (if (value != null && value !is String) null else value as String?).toEnum(
              defaultValue = defaultValue,
            )
          }
          .distinctUntilChanged()
      }
      .collectAsState(initial = defaultValue)

  return remember(key) {
    object : MutableState<T> {
      override var value: T
        get() = state.value
        set(value) {
          coroutineScope.launch { context.dataStore.edit { it[key] = value.name } }
        }

      override fun component1() = value

      override fun component2(): (T) -> Unit = { value = it }
    }
  }
}
