package in.rahulja.materialhn.data;

import android.content.Context;
import android.database.Cursor;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.RobolectricTestRunner;

import java.io.File;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RunWith(RobolectricTestRunner.class)
public class MigrationTest {

    private List<Migration> captureMigrations() {
        // Mock the builder
        RoomDatabase.Builder<MaterialisticDatabase> builder = mock(RoomDatabase.Builder.class);
        when(builder.addMigrations(any())).thenReturn(builder);
        when(builder.enableMultiInstanceInvalidation()).thenReturn(builder);
        when(builder.fallbackToDestructiveMigration()).thenReturn(builder);

        // Call the method that adds migrations
        MaterialisticDatabase.setupBuilder(builder);

        // Capture the migrations
        ArgumentCaptor<Migration> captor = ArgumentCaptor.forClass(Migration.class);
        // addMigrations takes varargs, and we pass 4 migrations in setupBuilder
        verify(builder).addMigrations(captor.capture(), captor.capture(), captor.capture(), captor.capture());

        return captor.getAllValues();
    }

    private Migration findMigration(List<Migration> migrations, int start, int end) {
        for (Migration m : migrations) {
            if (m.startVersion == start && m.endVersion == end) {
                return m;
            }
        }
        return null;
    }

    @Test
    public void testMigration5to6() {
        List<Migration> migrations = captureMigrations();

        Migration migration5to6 = findMigration(migrations, 5, 6);

        assertNotNull("Migration 5->6 should be added", migration5to6);

        // Test the migration execution
        SupportSQLiteDatabase db = mock(SupportSQLiteDatabase.class);
        migration5to6.migrate(db);

        verify(db).execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_read_itemid ON read(itemid)");
        verify(db).execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_readable_itemid ON readable(itemid)");
        verify(db).execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_saved_itemid ON saved(itemid)");
        verify(db).execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sync_queue_itemid ON sync_queue(itemid)");
    }

    private int queryInt(SupportSQLiteDatabase db, String sql) {
        Cursor cursor = db.query(sql);
        try {
            assertTrue(cursor.moveToFirst());
            return cursor.getInt(0);
        } finally {
            cursor.close();
        }
    }

    private String queryString(SupportSQLiteDatabase db, String sql) {
        Cursor cursor = db.query(sql);
        try {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        } finally {
            cursor.close();
        }
    }

    private void assertUniqueIndex(SupportSQLiteDatabase db, String indexName) {
        String sql = queryString(db,
                "SELECT `sql` FROM `sqlite_master` WHERE type='index' AND name='" + indexName + "'");
        assertNotNull("index " + indexName + " should exist", sql);
        assertTrue("index " + indexName + " should be unique: " + sql,
                sql.toUpperCase().contains("UNIQUE"));
    }

    @Test
    public void testMigration6to7_healsOldVariant7d75() {
        Migration migration6to7 = findMigration(captureMigrations(), 6, 7);
        assertNotNull("Migration 6->7 should be added", migration6to7);

        Context context = ApplicationProvider.getApplicationContext();
        MaterialisticDatabase roomDb = Room.inMemoryDatabaseBuilder(context, MaterialisticDatabase.class)
                .allowMainThreadQueries()
                .build();
        try {
            SupportSQLiteDatabase db = roomDb.getOpenHelper().getWritableDatabase();
            db.execSQL("DROP TABLE IF EXISTS `sync_queue`");
            db.execSQL("DROP TABLE IF EXISTS `saved`");
            db.execSQL("DROP TABLE IF EXISTS `read`");
            db.execSQL("DROP TABLE IF EXISTS `readable`");

            // Old v6 variant (identityHash 7d75a7ba...): table named `Readable` with NO
            // index_readable_itemid (v4.7.0 entity had no indices), non-unique read index,
            // no saved/sync_queue indexes, duplicate rows in every table.
            db.execSQL("CREATE TABLE `Readable` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT, `content` TEXT)");
            db.execSQL("CREATE TABLE `read` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT)");
            db.execSQL("CREATE INDEX `index_read_itemid` ON `read` (`itemid`)");
            db.execSQL("CREATE TABLE `saved` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT, `url` TEXT, `title` TEXT, `time` TEXT)");
            db.execSQL("CREATE TABLE `sync_queue` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT)");

            db.execSQL("INSERT INTO `Readable` (`_id`, `itemid`, `content`) VALUES (40, 'a', 'ca'), (41, 'b', 'cb'), (42, 'a', 'ca-duplicate')");
            db.execSQL("INSERT INTO `read` (`_id`, `itemid`) VALUES (20, 'x'), (21, 'x'), (22, 'y')");
            db.execSQL("INSERT INTO `saved` (`_id`, `itemid`, `url`, `title`, `time`) VALUES "
                    + "(10, 's1', 'u1', 't1', '1'), (11, 's1', 'u2', 't2', '2'), (12, 's2', 'u3', 't3', '3')");
            db.execSQL("INSERT INTO `sync_queue` (`_id`, `itemid`) VALUES (30, 'q1'), (31, 'q1'), (32, 'q2')");

            migration6to7.migrate(db);

            // Dedupe kept MIN(_id) per itemid
            assertEquals(2, queryInt(db, "SELECT COUNT(*) FROM `saved`"));
            assertEquals(10, queryInt(db, "SELECT `_id` FROM `saved` WHERE `itemid`='s1'"));
            assertEquals(12, queryInt(db, "SELECT `_id` FROM `saved` WHERE `itemid`='s2'"));
            assertEquals(2, queryInt(db, "SELECT COUNT(*) FROM `sync_queue`"));
            assertEquals(30, queryInt(db, "SELECT `_id` FROM `sync_queue` WHERE `itemid`='q1'"));
            assertEquals(2, queryInt(db, "SELECT COUNT(*) FROM `read`"));
            assertEquals(20, queryInt(db, "SELECT `_id` FROM `read` WHERE `itemid`='x'"));

            // Unique indexes exist
            assertUniqueIndex(db, "index_saved_itemid");
            assertUniqueIndex(db, "index_sync_queue_itemid");
            assertUniqueIndex(db, "index_read_itemid");
            assertUniqueIndex(db, "index_readable_itemid");

            // Table renamed to lowercase, dup readable rows deduped keeping MIN(_id)
            assertEquals(40, queryInt(db, "SELECT `_id` FROM `readable` WHERE `itemid`='a'"));
            assertEquals("readable", queryString(db,
                    "SELECT name FROM sqlite_master WHERE type='table' AND lower(name)='readable'"));
            assertEquals(2, queryInt(db, "SELECT COUNT(*) FROM `readable`"));
            assertEquals("ca", queryString(db, "SELECT `content` FROM `readable` WHERE `itemid`='a'"));
        } finally {
            roomDb.close();
        }
    }

    @Test
    public void testMigration6to7_healsVariant5fd8() {
        Migration migration6to7 = findMigration(captureMigrations(), 6, 7);
        assertNotNull("Migration 6->7 should be added", migration6to7);

        Context context = ApplicationProvider.getApplicationContext();
        MaterialisticDatabase roomDb = Room.inMemoryDatabaseBuilder(context, MaterialisticDatabase.class)
                .allowMainThreadQueries()
                .build();
        try {
            SupportSQLiteDatabase db = roomDb.getOpenHelper().getWritableDatabase();
            db.execSQL("DROP TABLE IF EXISTS `sync_queue`");
            db.execSQL("DROP TABLE IF EXISTS `saved`");
            db.execSQL("DROP TABLE IF EXISTS `read`");
            db.execSQL("DROP TABLE IF EXISTS `readable`");

            // Newer v6 variant (identityHash 5fd8bb51...): lowercase `readable`,
            // unique indexes on read/saved/sync_queue already present. `readable` index
            // omitted here so duplicate readable rows can exist to prove dedupe;
            // the migration must (re)create it unique either way.
            db.execSQL("CREATE TABLE `readable` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT, `content` TEXT)");
            db.execSQL("CREATE TABLE `read` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT)");
            db.execSQL("CREATE UNIQUE INDEX `index_read_itemid` ON `read` (`itemid`)");
            db.execSQL("CREATE TABLE `saved` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT, `url` TEXT, `title` TEXT, `time` TEXT)");
            db.execSQL("CREATE UNIQUE INDEX `index_saved_itemid` ON `saved` (`itemid`)");
            db.execSQL("CREATE TABLE `sync_queue` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT)");
            db.execSQL("CREATE UNIQUE INDEX `index_sync_queue_itemid` ON `sync_queue` (`itemid`)");

            db.execSQL("INSERT INTO `readable` (`_id`, `itemid`, `content`) VALUES (40, 'a', 'ca'), (42, 'a', 'ca-duplicate')");
            db.execSQL("INSERT INTO `read` (`_id`, `itemid`) VALUES (20, 'x')");
            db.execSQL("INSERT INTO `saved` (`_id`, `itemid`, `url`, `title`, `time`) VALUES (10, 's1', 'u1', 't1', '1')");
            db.execSQL("INSERT INTO `sync_queue` (`_id`, `itemid`) VALUES (30, 'q1')");

            migration6to7.migrate(db);

            // Rows preserved, indexes still unique, table already lowercase
            assertEquals(1, queryInt(db, "SELECT COUNT(*) FROM `saved`"));
            assertEquals(10, queryInt(db, "SELECT `_id` FROM `saved` WHERE `itemid`='s1'"));
            assertEquals(1, queryInt(db, "SELECT COUNT(*) FROM `sync_queue`"));
            assertEquals(1, queryInt(db, "SELECT COUNT(*) FROM `read`"));
            assertEquals("readable", queryString(db,
                    "SELECT name FROM sqlite_master WHERE type='table' AND lower(name)='readable'"));
            assertEquals(1, queryInt(db, "SELECT COUNT(*) FROM `readable`"));
            assertEquals(40, queryInt(db, "SELECT `_id` FROM `readable` WHERE `itemid`='a'"));
            assertEquals("ca", queryString(db, "SELECT `content` FROM `readable` WHERE `itemid`='a'"));
            assertUniqueIndex(db, "index_saved_itemid");
            assertUniqueIndex(db, "index_sync_queue_itemid");
            assertUniqueIndex(db, "index_read_itemid");
            assertUniqueIndex(db, "index_readable_itemid");
        } finally {
            roomDb.close();
        }
    }

    @Test
    public void testMigration6to7_roomReopenValidatesOldVariant7d75() {
        Context context = ApplicationProvider.getApplicationContext();
        File dbFile = new File(context.getCacheDir(), "migration6to7-reopen-test.db");
        dbFile.delete();
        android.database.sqlite.SQLiteDatabase rawDb =
                android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null);
        try {
            // Faithful on-device v4.7.0 (7d75...) file: `Readable` table with NO
            // index_readable_itemid, non-unique read index, no saved/sync_queue indexes,
            // duplicate rows, room_master_table holding the old identity hash.
            rawDb.execSQL("CREATE TABLE `Readable` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT, `content` TEXT)");
            rawDb.execSQL("CREATE TABLE `read` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT)");
            rawDb.execSQL("CREATE INDEX `index_read_itemid` ON `read` (`itemid`)");
            rawDb.execSQL("CREATE TABLE `saved` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT, `url` TEXT, `title` TEXT, `time` TEXT)");
            rawDb.execSQL("CREATE TABLE `sync_queue` (`_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `itemid` TEXT)");
            rawDb.execSQL("INSERT INTO `Readable` (`_id`, `itemid`, `content`) VALUES (40, 'a', 'ca'), (41, 'b', 'cb'), (42, 'a', 'ca-duplicate')");
            rawDb.execSQL("INSERT INTO `read` (`_id`, `itemid`) VALUES (20, 'x'), (21, 'x'), (22, 'y')");
            rawDb.execSQL("INSERT INTO `saved` (`_id`, `itemid`, `url`, `title`, `time`) VALUES (10, 's1', 'u1', 't1', '1'), (11, 's1', 'u2', 't2', '2'), (12, 's2', 'u3', 't3', '3')");
            rawDb.execSQL("INSERT INTO `sync_queue` (`_id`, `itemid`) VALUES (30, 'q1'), (31, 'q1'), (32, 'q2')");
            rawDb.execSQL("CREATE TABLE IF NOT EXISTS `room_master_table` (`id` INTEGER PRIMARY KEY, `identity_hash` TEXT)");
            rawDb.execSQL("INSERT OR REPLACE INTO `room_master_table` VALUES (42, '7d75a7bae30a1a387fca088f58a48155')");
            rawDb.setVersion(6);
        } finally {
            rawDb.close();
        }

        MaterialisticDatabase roomDb = MaterialisticDatabase.setupBuilder(
                Room.databaseBuilder(context, MaterialisticDatabase.class, dbFile.getAbsolutePath()))
                .allowMainThreadQueries()
                .build();
        try {
            // Opening triggers Room upgrade 6->7 plus schema validation;
            // throws IllegalStateException if the migration leaves schema mismatched.
            SupportSQLiteDatabase db = roomDb.getOpenHelper().getWritableDatabase();
            assertEquals("readable", queryString(db,
                    "SELECT name FROM sqlite_master WHERE type='table' AND lower(name)='readable'"));
            assertEquals(2, queryInt(db, "SELECT COUNT(*) FROM `readable`"));
            assertEquals(40, queryInt(db, "SELECT `_id` FROM `readable` WHERE `itemid`='a'"));
            assertEquals(2, queryInt(db, "SELECT COUNT(*) FROM `saved`"));
            assertUniqueIndex(db, "index_readable_itemid");
            assertUniqueIndex(db, "index_saved_itemid");
            assertUniqueIndex(db, "index_sync_queue_itemid");
            assertUniqueIndex(db, "index_read_itemid");
        } finally {
            roomDb.close();
            dbFile.delete();
        }
    }
}
