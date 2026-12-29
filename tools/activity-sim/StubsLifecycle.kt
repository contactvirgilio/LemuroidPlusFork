package androidx.lifecycle
open class ViewModel
interface ViewModelProvider { interface Factory { fun <T : ViewModel> create(modelClass: Class<T>): T } }
val ViewModel.viewModelScope get() = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
