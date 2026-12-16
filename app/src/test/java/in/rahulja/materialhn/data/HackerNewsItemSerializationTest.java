package in.rahulja.materialhn.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.Parcel;
import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import java.lang.reflect.Field;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class HackerNewsItemSerializationTest {

    private static final String WIRE_JSON =
            "{\"id\":123,\"deleted\":false,\"type\":\"story\",\"by\":\"alice\","
                    + "\"time\":1700000000,\"text\":\"body\",\"dead\":false,\"parent\":99,"
                    + "\"kids\":[7,8],\"url\":\"https://example.com/a\",\"score\":42,"
                    + "\"title\":\"A story\",\"descendants\":7}";

    private static final String[] WIRE_FIELDS = {
        "id", "deleted", "type", "by", "time", "text", "dead", "parent", "kids", "url",
        "score", "title", "descendants"
    };

    @Test
    public void everyWireFieldHasExplicitSerializedName() throws Exception {
        for (String name : WIRE_FIELDS) {
            Field field = HackerNewsItem.class.getDeclaredField(name);
            SerializedName serializedName = field.getAnnotation(SerializedName.class);
            assertNotNull("missing @SerializedName on " + name, serializedName);
            assertEquals(name, serializedName.value());
        }
    }

    @Test
    public void parsesWireJson() {
        HackerNewsItem item = new Gson().fromJson(WIRE_JSON, HackerNewsItem.class);
        assertNotNull(item);
        assertEquals(123L, item.getLongId());
        assertEquals("story", item.getRawType());
        assertEquals("alice", item.getBy());
        assertEquals(1700000000L, item.getTime());
        assertEquals("body", item.getText());
        assertEquals(99, Integer.parseInt(item.getParent()));
        assertArrayEquals(new long[] {7, 8}, item.getKids());
        assertEquals("https://example.com/a", item.getRawUrl());
        assertEquals(42, item.getScore());
        assertEquals("A story", item.getTitle());
        assertEquals(7, item.getDescendants());
        assertFalse(item.isDead());
        assertFalse(item.isDeleted());
    }

    @Test
    public void parcelRoundTripPreservesWireFields() {
        HackerNewsItem item = new Gson().fromJson(WIRE_JSON, HackerNewsItem.class);
        item.setIsViewed(true);
        item.setFavorite(true);

        Parcel parcel = Parcel.obtain();
        try {
            item.writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            HackerNewsItem copy = HackerNewsItem.CREATOR.createFromParcel(parcel);

            assertEquals(item.getLongId(), copy.getLongId());
            assertEquals(item.getTitle(), copy.getTitle());
            assertEquals(item.getBy(), copy.getBy());
            assertEquals(item.getTime(), copy.getTime());
            assertEquals(item.getRawUrl(), copy.getRawUrl());
            assertEquals(item.getRawType(), copy.getRawType());
            assertEquals(item.getText(), copy.getText());
            assertEquals(item.getScore(), copy.getScore());
            assertEquals(item.getDescendants(), copy.getDescendants());
            assertEquals(item.getParent(), copy.getParent());
            assertArrayEquals(item.getKids(), copy.getKids());
            assertTrue(copy.isViewed());
            assertTrue(copy.isFavorite());
        } finally {
            parcel.recycle();
        }
    }
}
