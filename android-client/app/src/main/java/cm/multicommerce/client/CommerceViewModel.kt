package cm.multicommerce.client

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.util.concurrent.Executors

data class CommerceUiState(val snapshot: LocalSnapshot?=null,val busy: Boolean=false,val refreshNeeded: Boolean=false)

// Owns the repository lifecycle and execution queue, not the Activity or a Compose callback.
// Form state is still in the screen; it will be migrated separately, without changing commands.
class CommerceViewModel(internal val repository: LocalCommerce,private val sessionActive: ()->Boolean): ViewModel() {
    val workspace=CommerceWorkspaceState()
    private val worker=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private val gate=AccessRequestGate()
    @Volatile private var closed=false
    private val queuedReads=java.util.ArrayDeque<()->Unit>()
    private fun drainReads() {
        if(!closed && !state.busy && queuedReads.isNotEmpty())queuedReads.removeFirst().invoke()
    }
    fun saveSupplyDraft(kind: String,operation: String,payload: String,onResult: (Boolean)->Unit={}) {
        if(closed)return
        worker.execute {
            val result=runCatching {check(sessionActive()) {"SESSION_INVALID"};repository.saveSupplyDraft(kind,operation,payload)}
            main.post {if(!closed && sessionActive())onResult(result.getOrDefault(false))}
        }
    }
    var state by mutableStateOf(CommerceUiState())
        private set
    fun execute(work: ()->Unit,onComplete: (CommerceCommandEngine.Outcome<LocalSnapshot>)->Unit) {
        val request=gate.begin()
        if(request<0)return
        state=state.copy(busy=true)
        worker.execute {
            if(!gate.isCurrent(request))return@execute
            val result=CommerceCommandEngine.execute(
                {check(sessionActive()) {"SESSION_INVALID"}},
                {work()},
                java.util.concurrent.Callable {repository.snapshot()})
            main.post {
                if(gate.finish(request)) {
                    if(!sessionActive()) {state=CommerceUiState();return@post}
                    state=state.copy(
                        busy=false,
                        snapshot=result.snapshot ?: state.snapshot,
                        refreshNeeded=if(result.commandSucceeded)result.refreshError!=null else state.refreshNeeded)
                    try {onComplete(result)} finally {drainReads()}
                }
            }
        }
    }
    fun <T> read(request: CommerceQuery<T>,onSuccess: (T)->Unit,onFailure: (Throwable)->Unit) {
        if(closed){onFailure(IllegalStateException("SESSION_CLOSED"));return}
        if(state.busy) {
            if(queuedReads.size>=32)onFailure(IllegalStateException("READ_QUEUE_FULL"))
            else queuedReads.addLast {read(request,onSuccess,onFailure)}
            return
        }
        val id=gate.begin()
        if(id<0){onFailure(IllegalStateException("READ_UNAVAILABLE"));return}
        state=state.copy(busy=true)
        worker.execute {
            if(!gate.isCurrent(id))return@execute
            val result=runCatching {
                check(sessionActive()) {"SESSION_INVALID"}
                request.execute(repository)
            }
            main.post {
                if(gate.finish(id)) {
                    if(!sessionActive()) {state=CommerceUiState();return@post}
                    state=state.copy(busy=false)
                    try {result.fold(onSuccess,onFailure)} finally {drainReads()}
                }
            }
        }
    }
    override fun onCleared() {
        closed=true
        queuedReads.clear()
        gate.close()
        workspace.clear()
        state=CommerceUiState()
        worker.execute {try {repository.clearDocumentExports()} finally {repository.close()}}
        worker.shutdown()
    }
    class Factory(private val repository: ()->LocalCommerce,private val sessionActive: ()->Boolean): ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T: ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CommerceViewModel::class.java))
            return CommerceViewModel(repository(),sessionActive) as T
        }
    }
}
