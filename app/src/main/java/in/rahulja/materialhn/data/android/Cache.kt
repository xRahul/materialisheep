/*
 * Copyright (c) 2018 Ha Duy Trung
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package `in`.rahulja.materialhn.data.android

import android.annotation.SuppressLint
import `in`.rahulja.materialhn.DataModule
import `in`.rahulja.materialhn.data.LocalCache
import `in`.rahulja.materialhn.data.MaterialisticDatabase
import `in`.rahulja.materialhn.data.ReadStoriesDao
import `in`.rahulja.materialhn.data.ReadableDao
import `in`.rahulja.materialhn.data.SavedStoriesDao
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.core.Scheduler
import javax.inject.Inject
import javax.inject.Named

/**
 * A Room-backed implementation of [LocalCache].
 */
class Cache @Inject constructor(
    private val database: MaterialisticDatabase,
    private val savedStoriesDao: SavedStoriesDao,
    private val readStoriesDao: ReadStoriesDao,
    private val readableDao: ReadableDao,
    @param:Named(DataModule.MAIN_THREAD) private val mainScheduler: Scheduler,
) : LocalCache {

    private val insertCounter = java.util.concurrent.atomic.AtomicInteger(0)

    override fun getReadability(itemId: String?) = itemId?.let { readableDao.selectByItemId(it) }?.content

    override fun putReadability(itemId: String?, content: String?) {
        readableDao.insert(MaterialisticDatabase.Readable(itemId, content))
        if (insertCounter.incrementAndGet() % 50 == 0) {
            readableDao.prune()
        }
    }

    override fun isViewed(itemId: String?) = itemId?.let { readStoriesDao.selectByItemId(it) } != null

    override fun isViewed(itemIds: List<String>): List<Boolean> {
        val viewed = readStoriesDao.selectByItemIds(itemIds).map { it.itemId }.toHashSet()
        return itemIds.map { viewed.contains(it) }
    }

    @SuppressLint("CheckResult")
    override fun setViewed(itemId: String?) {
        if (itemId == null) return
        readStoriesDao.insert(MaterialisticDatabase.ReadStory(itemId))
        Observable.just(itemId)
            .map { database.createReadUri(it) }
            .observeOn(mainScheduler)
            .subscribe({ database.setLiveValue(it) }, { t -> android.util.Log.e("Cache", "Failed to set live value", t) })
    }

    override fun isFavorite(itemId: String?) = itemId?.let { savedStoriesDao.selectByItemId(it) } != null

    override fun isFavorite(itemIds: List<String>): List<Boolean> {
        val favorites = savedStoriesDao.selectByItemIds(itemIds).map { it.itemId }.toHashSet()
        return itemIds.map { favorites.contains(it) }
    }
}
