package com.autumnsun.navigator

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Activity kapsamlı navigasyon event kanalı.
 *
 * Fragment'lar `activityViewModels()`, Activity `viewModels()` ile aynı instance'a erişir.
 * [Channel] sayesinde her event yalnızca bir kez tüketilir. Activity STARTED değilken
 * (ör. rotasyon sırasında) gönderilen event'ler buffer'da bekler, kaybolmaz.
 */
class NavigatorViewModel : ViewModel() {

    private val _events = Channel<NavigationEvent>(Channel.BUFFERED)
    val events: Flow<NavigationEvent> = _events.receiveAsFlow()

    fun navigate(event: NavigationEvent) {
        _events.trySend(event)
    }
}
