package `in`.rahulja.materialhn

import `in`.rahulja.materialhn.data.Item
import `in`.rahulja.materialhn.data.ItemManager
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class StoryListViewModelTest {

    @Mock
    lateinit var itemManager: ItemManager

    @Mock
    lateinit var item: Item

    private lateinit var viewModel: StoryListViewModel

    // Use Unconfined to execute immediately on the current thread (Main in Robolectric)
    private val testDispatcher = Dispatchers.Unconfined

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        // We don't need setMain if we use Robolectric and don't rely on TestDispatcher controlling time.
        // We inject the dispatcher.
        viewModel = StoryListViewModel(itemManager, testDispatcher)
    }

    @Test
    fun getStories_fetches_items_and_updates_state() {
        // Arrange
        val items = arrayOf(item)
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT)).thenReturn(items)

        // Act
        viewModel.getStories("filter", ItemManager.MODE_DEFAULT)
        // Ensure coroutines launched on Main (via viewModelScope) are executed.
        ShadowLooper.idleMainLooper()

        // Assert
        val state = viewModel.stories.value
        assertNotNull(state.current)
        assertEquals(1, state.current?.size)
        assertEquals(item, state.current?.get(0))
        assertNull(state.previous)
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun refreshStories_updates_previous_and_current_state() {
        // Arrange
        val items1 = arrayOf(item)
        val items2 = arrayOf(item, item)
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT)).thenReturn(items1)

        // Act - First Load
        viewModel.getStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Assert First Load
        assertEquals(1, viewModel.stories.value.current?.size)

        // Arrange - Second Load (Refresh)
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT)).thenReturn(items2)

        // Act - Refresh
        viewModel.refreshStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Assert Refresh
        val state = viewModel.stories.value
        assertEquals(2, state.current?.size) // New list
        assertEquals(1, state.previous?.size) // Old list
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun getStories_does_nothing_if_data_already_loaded() {
        // Arrange
        val items = arrayOf(item)
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT)).thenReturn(items)

        // Act - First Load
        viewModel.getStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Act - Call again
        viewModel.getStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Assert
        // Verify itemManager.getStories called only once?
        // Mockito verify
        org.mockito.Mockito.verify(itemManager, org.mockito.Mockito.times(1)).getStories("filter", ItemManager.MODE_DEFAULT)
    }

    @Test
    fun getStories_failure_exposes_error_and_allows_retry() {
        // Arrange - first call fails, retry succeeds
        val items = arrayOf(item)
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT))
            .thenThrow(RuntimeException("offline"))
            .thenReturn(items)

        // Act - first load
        viewModel.getStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Assert - failure exposed, no false empty success
        val failedState = viewModel.stories.value
        assertNull(failedState.current)
        assertFalse(failedState.isLoading)
        assertEquals("offline", failedState.error?.message)

        // Act - retry via refresh
        viewModel.refreshStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Assert - retry succeeds
        val retryState = viewModel.stories.value
        assertEquals(1, retryState.current?.size)
        assertNull(retryState.error)
        assertFalse(retryState.isLoading)
    }

    @Test
    fun refreshFailure_preservesPreviousStories() {
        // Arrange - successful first load
        val items = arrayOf(item)
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT)).thenReturn(items)
        viewModel.getStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()
        assertEquals(1, viewModel.stories.value.current?.size)

        // Arrange - failing refresh
        `when`(itemManager.getStories("filter", ItemManager.MODE_DEFAULT))
            .thenThrow(RuntimeException("offline"))

        // Act - refresh
        viewModel.refreshStories("filter", ItemManager.MODE_DEFAULT)
        ShadowLooper.idleMainLooper()

        // Assert - old stories remain, error exposed
        val state = viewModel.stories.value
        assertEquals(1, state.current?.size)
        assertEquals(item, state.current?.get(0))
        assertNotNull(state.error)
        assertFalse(state.isLoading)
    }
}
