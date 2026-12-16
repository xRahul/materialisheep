package in.rahulja.materialhn.data;

import androidx.annotation.WorkerThread;

/**
 * Narrow blocking read port for callers that run on a worker thread (widget,
 * sync, ViewModel IO work) and do not need the Rx callback APIs.
 */
public interface ItemReader {

    /**
     * Gets an array of stories.
     *
     * @param filter    the filter to apply to the stories
     * @param cacheMode the cache mode to use
     * @return an array of stories; an empty array means a successful fetch with no stories
     * @throws RuntimeException if the stories could not be fetched; never reported as an empty
     *                          success. I/O failures are preserved as the cause; HTTP failures
     *                          carry the status code in the message
     */
    @WorkerThread
    Item[] getStories(String filter, @ItemManager.CacheMode int cacheMode);

    /**
     * Gets an individual item by its ID.
     *
     * @param itemId    the ID of the item to get
     * @param cacheMode the cache mode to use
     * @return the item, or `null` if the item could not be found
     */
    @WorkerThread
    Item getItem(String itemId, @ItemManager.CacheMode int cacheMode);

    /**
     * Gets an array of items by their IDs synchronously.
     *
     * @param itemIds   the IDs of the items to get
     * @param cacheMode the cache mode to use
     * @return an array of items
     */
    @WorkerThread
    Item[] getItems(String[] itemIds, @ItemManager.CacheMode int cacheMode);
}
