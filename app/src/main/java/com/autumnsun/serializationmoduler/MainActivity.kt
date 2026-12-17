package com.autumnsun.serializationmoduler

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.autumnsun.feature.detail.DetailFragment
import com.autumnsun.feature.form.FormFragment
import com.autumnsun.feature.todos.ui.TodosFragment
import com.autumnsun.navigator.NavigationEvent
import com.autumnsun.navigator.NavigatorViewModel
import kotlinx.coroutines.launch

/**
 * Tek Activity: navigator event'lerini dinler ve fragment geçişlerini FragmentManager ile manuel yapar.
 * Hangi event'in hangi feature fragment'ını açacağını bilen tek yer burası.
 */
class MainActivity : AppCompatActivity() {

    private val navigator: NavigatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            // Klavye açıkken form alanları altında kalmasın diye IME inset'i de dahil ediliyor.
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // Rotasyon / process death sonrasında mevcut fragment'ları FragmentManager kendisi geri yükler.
        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                setReorderingAllowed(true)
                replace(R.id.fragment_container, FormFragment())
            }
        }

        // Event'ler sadece STARTED iken işlenir; state kaydedildikten sonra commit riski olmaz.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                navigator.events.collect { handleNavigation(it) }
            }
        }
    }

    private fun handleNavigation(event: NavigationEvent) {
        when (event) {
            is NavigationEvent.OpenProfileDetail -> supportFragmentManager.commit {
                setReorderingAllowed(true)
                replace(R.id.fragment_container, DetailFragment.newInstance(event.profileJson))
                addToBackStack(null)
            }

            NavigationEvent.OpenTodos -> supportFragmentManager.commit {
                setReorderingAllowed(true)
                replace(R.id.fragment_container, TodosFragment())
                addToBackStack(null)
            }

            NavigationEvent.Back -> onBackPressedDispatcher.onBackPressed()
        }
    }
}
