package in.rahulja.materialhn.data;

import androidx.lifecycle.FlowLiveDataConversions;
import androidx.lifecycle.LiveData;
import kotlinx.coroutines.channels.BufferOverflow;
import kotlinx.coroutines.flow.MutableSharedFlow;
import kotlinx.coroutines.flow.SharedFlow;
import kotlinx.coroutines.flow.SharedFlowKt;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.room.ColumnInfo;
import androidx.room.Dao;
import androidx.room.Database;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.PrimaryKey;
import androidx.room.Query;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.BaseColumns;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.util.List;

@Database(entities = {
        MaterialisticDatabase.SavedStory.class,
        MaterialisticDatabase.ReadStory.class,
        MaterialisticDatabase.Readable.class,
        MaterialisticDatabase.SyncQueueEntry.class
}, version = 7, exportSchema = true)
/**
 * A Room database for storing saved stories, read stories, and readable
 * content.
 */
public abstract class MaterialisticDatabase extends RoomDatabase {

    private static final String BASE_URI = "content://in.rahulja.materialhn";

    private static MaterialisticDatabase sInstance;
    private final MutableSharedFlow<Uri> mEventsFlow =
            SharedFlowKt.MutableSharedFlow(0, 64, BufferOverflow.DROP_OLDEST);
    private final LiveData<Uri> mLiveData =
            FlowLiveDataConversions.asLiveData(mEventsFlow);

    /**
     * Gets the singleton instance of the database.
     *
     * @param context the application context
     * @return the singleton instance of the database
     */
    public static synchronized MaterialisticDatabase getInstance(Context context) {
        if (sInstance == null) {
            sInstance = setupBuilder(Room.databaseBuilder(context.getApplicationContext(),
                    MaterialisticDatabase.class,
                    DbConstants.DB_NAME))
                    .build();
        }
        return sInstance;
    }

    @VisibleForTesting
    protected static Builder<MaterialisticDatabase> setupBuilder(Builder<MaterialisticDatabase> builder) {
        return builder.enableMultiInstanceInvalidation()
                .fallbackToDestructiveMigration()
                .addMigrations(new Migration(3, 4) {
            @Override
            public void migrate(@NonNull SupportSQLiteDatabase database) {
                database.execSQL(DbConstants.SQL_CREATE_SAVED_TABLE);
                database.execSQL(DbConstants.SQL_INSERT_FAVORITE_SAVED);
                database.execSQL(DbConstants.SQL_DROP_FAVORITE_TABLE);

                database.execSQL(DbConstants.SQL_CREATE_READ_TABLE);
                database.execSQL(DbConstants.SQL_INSERT_VIEWED_READ);
                database.execSQL(DbConstants.SQL_DROP_VIEWED_TABLE);

                database.execSQL(DbConstants.SQL_CREATE_READABLE_TABLE);
                database.execSQL(DbConstants.SQL_INSERT_READABILITY_READABLE);
                database.execSQL(DbConstants.SQL_DROP_READABILITY_TABLE);
            }
        }, new Migration(4, 5) {
            @Override
            public void migrate(@NonNull SupportSQLiteDatabase database) {
                database.execSQL(DbConstants.SQL_CREATE_SYNC_QUEUE_TABLE);
            }
        }, new Migration(5, 6) {
            @Override
            public void migrate(@NonNull SupportSQLiteDatabase database) {
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_read_itemid ON read(itemid)");
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_readable_itemid ON readable(itemid)");
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_saved_itemid ON saved(itemid)");
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sync_queue_itemid ON sync_queue(itemid)");
            }
        }, new Migration(6, 7) {
            @Override
            public void migrate(@NonNull SupportSQLiteDatabase database) {
                database.execSQL("DELETE FROM `saved` WHERE `_id` NOT IN (SELECT MIN(`_id`) FROM `saved` GROUP BY `itemid`)");
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_saved_itemid` ON `saved` (`itemid`)");
                database.execSQL("DELETE FROM `sync_queue` WHERE `_id` NOT IN (SELECT MIN(`_id`) FROM `sync_queue` GROUP BY `itemid`)");
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_queue_itemid` ON `sync_queue` (`itemid`)");
                database.execSQL("DELETE FROM `read` WHERE `_id` NOT IN (SELECT MIN(`_id`) FROM `read` GROUP BY `itemid`)");
                database.execSQL("DROP INDEX IF EXISTS `index_read_itemid`");
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_read_itemid` ON `read` (`itemid`)");
                String storedName = null;
                try (Cursor cursor = database.query("SELECT name FROM sqlite_master WHERE type='table' AND lower(name)='readable'")) {
                    if (cursor.moveToFirst()) {
                        storedName = cursor.getString(0);
                    }
                }
                if (storedName != null) {
                    if (!storedName.equals("readable")) {
                        // SQLite rejects case-only rename ("already another table ... readable"); go via temp name.
                        database.execSQL("ALTER TABLE `" + storedName + "` RENAME TO `readable_v6_migration_tmp`");
                        database.execSQL("ALTER TABLE `readable_v6_migration_tmp` RENAME TO `readable`");
                    }
                    // v4.7.0 (7d75...) DBs have no index_readable_itemid and may hold dup rows;
                    // dedupe before creating the unique index Room validation expects.
                    database.execSQL("DELETE FROM `readable` WHERE `_id` NOT IN (SELECT MIN(`_id`) FROM `readable` GROUP BY `itemid`)");
                    database.execSQL("DROP INDEX IF EXISTS `index_readable_itemid`");
                    database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_readable_itemid` ON `readable` (`itemid`)");
                }
            }
        });
    }

    /**
     * Gets the base URI for saved stories.
     *
     * @return the base URI for saved stories
     */
    public static Uri getBaseSavedUri() {
        return Uri.parse(BASE_URI).buildUpon().appendPath("saved").build();
    }

    /**
     * Gets the base URI for read stories.
     *
     * @return the base URI for read stories
     */
    public static Uri getBaseReadUri() {
        return Uri.parse(BASE_URI).buildUpon().appendPath("read").build();
    }

    public abstract SavedStoriesDao getSavedStoriesDao();

    public abstract ReadStoriesDao getReadStoriesDao();

    public abstract ReadableDao getReadableDao();

    public abstract SyncQueueDao getSyncQueueDao();

    /**
     * Gets a {@link SharedFlow} that is notified of changes to the database.
     *
     * @return a {@link SharedFlow} that is notified of changes to the database
     */
    public SharedFlow<Uri> getEventsFlow() {
        return mEventsFlow;
    }

    /**
     * Gets a {@link LiveData} that is notified of changes to the database.
     *
     * @return a {@link LiveData} that is notified of changes to the database
     */
    public LiveData<Uri> getLiveData() {
        return mLiveData;
    }

    /**
     * Emits a URI change notification to the database event bus in a thread-safe manner.
     * Safe to call from any background thread or dispatcher without crashing or dropping events.
     *
     * @param uri the URI of the changed data
     */
    public void setLiveValue(Uri uri) {
        if (uri != null) {
            mEventsFlow.tryEmit(uri);
        }
    }

    /**
     * Creates a URI for a read story.
     *
     * @param itemId the ID of the story
     * @return a URI for the read story
     */
    public Uri createReadUri(String itemId) {
        return MaterialisticDatabase.getBaseReadUri().buildUpon().appendPath(itemId).build();
    }

    /**
     * A Room entity that represents a read story.
     */
    @Entity(tableName = "read", indices = {@Index(value = "itemid", unique = true)})
    public static class ReadStory {
        @PrimaryKey(autoGenerate = true)
        @ColumnInfo(name = "_id")
        private int id;
        @ColumnInfo(name = "itemid")
        private String itemId;

        /**
         * Constructs a new {@code ReadStory}.
         *
         * @param itemId the ID of the story
         */
        public ReadStory(String itemId) {
            this.itemId = itemId;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getItemId() {
            return itemId;
        }

        public void setItemId(String itemId) {
            this.itemId = itemId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o)
                return true;
            if (o == null || getClass() != o.getClass())
                return false;

            ReadStory readStory = (ReadStory) o;
            return itemId != null ? itemId.equals(readStory.itemId) : readStory.itemId == null;
        }

        @Override
        public int hashCode() {
            return itemId != null ? itemId.hashCode() : 0;
        }
    }

    /**
     * A Room entity that represents readable content for a story.
     */
    @Entity(tableName = "readable", indices = {@Index(value = "itemid", unique = true)})
    public static class Readable {
        @PrimaryKey(autoGenerate = true)
        @ColumnInfo(name = "_id")
        private int id;
        @ColumnInfo(name = "itemid")
        private String itemId;
        private String content;

        /**
         * Constructs a new {@code Readable}.
         *
         * @param itemId  the ID of the story
         * @param content the readable content
         */
        public Readable(String itemId, String content) {
            this.itemId = itemId;
            this.content = content;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getItemId() {
            return itemId;
        }

        public void setItemId(String itemId) {
            this.itemId = itemId;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o)
                return true;
            if (o == null || getClass() != o.getClass())
                return false;

            Readable readable = (Readable) o;
            if (itemId != null ? !itemId.equals(readable.itemId) : readable.itemId != null)
                return false;
            return content != null ? content.equals(readable.content) : readable.content == null;
        }

        @Override
        public int hashCode() {
            int result = itemId != null ? itemId.hashCode() : 0;
            result = 31 * result + (content != null ? content.hashCode() : 0);
            return result;
        }
    }

    /**
     * A Room entity that represents a saved story.
     */
    @Entity(tableName = "saved", indices = {@Index(value = "itemid", unique = true)})
    public static class SavedStory {
        @PrimaryKey(autoGenerate = true)
        @ColumnInfo(name = "_id")
        private int id;
        @ColumnInfo(name = "itemid")
        private String itemId;
        private String url;
        private String title;
        private String time;

        /**
         * Creates a {@code SavedStory} from a {@link WebItem}.
         *
         * @param story the {@link WebItem} to convert
         * @return a {@code SavedStory}
         */
        static SavedStory from(WebItem story) {
            SavedStory savedStory = new SavedStory();
            savedStory.itemId = story.getId();
            savedStory.url = story.getUrl();
            savedStory.title = story.getDisplayedTitle();
            savedStory.time = String.valueOf(story instanceof Favorite ? ((Favorite) story).getTime()
                    : String.valueOf(System.currentTimeMillis()));
            return savedStory;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getItemId() {
            return itemId;
        }

        public void setItemId(String itemId) {
            this.itemId = itemId;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getTime() {
            return time;
        }

        public void setTime(String time) {
            this.time = time;
        }
    }

    /**
     * A Room entity that represents a sync queue entry.
     */
    @Entity(tableName = "sync_queue", indices = {@Index(value = "itemid", unique = true)})
    public static class SyncQueueEntry {
        @PrimaryKey(autoGenerate = true)
        @ColumnInfo(name = "_id")
        private int id;
        @ColumnInfo(name = "itemid")
        private String itemId;

        public SyncQueueEntry(String itemId) {
            this.itemId = itemId;
        }

        public int getId() {
            return id;
        }

        public void setId(int id) {
            this.id = id;
        }

        public String getItemId() {
            return itemId;
        }

        public void setItemId(String itemId) {
            this.itemId = itemId;
        }
    }

    static class DbConstants {
        static final String DB_NAME = "Materialistic.db";
        static final String SQL_CREATE_READ_TABLE = "CREATE TABLE read (_id INTEGER NOT NULL PRIMARY KEY, itemid TEXT)";
        static final String SQL_CREATE_READABLE_TABLE = "CREATE TABLE readable (_id INTEGER NOT NULL PRIMARY KEY, itemid TEXT, content TEXT)";
        static final String SQL_CREATE_SAVED_TABLE = "CREATE TABLE saved (_id INTEGER NOT NULL PRIMARY KEY, itemid TEXT, url TEXT, title TEXT, time TEXT)";
        static final String SQL_CREATE_SYNC_QUEUE_TABLE = "CREATE TABLE sync_queue (_id INTEGER NOT NULL PRIMARY KEY, itemid TEXT)";
        static final String SQL_INSERT_FAVORITE_SAVED = "INSERT INTO saved SELECT * FROM favorite";
        static final String SQL_INSERT_VIEWED_READ = "INSERT INTO read SELECT * FROM viewed";
        static final String SQL_INSERT_READABILITY_READABLE = "INSERT INTO readable SELECT * FROM readability";
        static final String SQL_DROP_FAVORITE_TABLE = "DROP TABLE IF EXISTS favorite";
        static final String SQL_DROP_VIEWED_TABLE = "DROP TABLE IF EXISTS viewed";
        static final String SQL_DROP_READABILITY_TABLE = "DROP TABLE IF EXISTS readability";
    }

    public interface FavoriteEntry extends BaseColumns {
        String COLUMN_NAME_ITEM_ID = "itemid";
        String COLUMN_NAME_URL = "url";
        String COLUMN_NAME_TITLE = "title";
        String COLUMN_NAME_TIME = "time";
    }
}
