package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityIdLookupTest {

    private static HeapArrayArchetypePool pool() {
        return new HeapArrayArchetypePool(new ComponentRegistry(new FieldRegistry(new StructRegistry())), List.of(), 8);
    }

    @Test
    void testZeroAndExtremeIds() {
        HeapArrayArchetypePool pool = pool();
        int[] ids = {0, -1, Integer.MIN_VALUE, Integer.MAX_VALUE, 1000};
        for (int i = 0; i < ids.length; i++) {
            pool.addEntity(ids[i], new CleanComponent[0]);
            assertEquals(ids[i], pool.getEntityID(i));
        }

        assertThrows(IllegalStateException.class, () -> pool.getEntityID(-1));
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(ids.length));
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(Integer.MAX_VALUE));
    }

    @Test
    void testHolesAcrossResize() {
        HeapArrayArchetypePool pool = pool();
        for (int id = 0; id < 48; id++) {
            pool.addEntity(id, new CleanComponent[0]);
        }

        pool.removeEntity(0);
        for (int id = 47; id >= 6; id--) {
            pool.removeEntity(id);
        }

        pool.trimCapacity();
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(0));
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(6));
        pool.reserveCapacity(128);
        pool.addEntity(Integer.MIN_VALUE, new CleanComponent[0]);
        assertEquals(Integer.MIN_VALUE, pool.getEntityID(0));
        for (int id = 1; id < 6; id++) {
            assertEquals(id, pool.getEntityID(id));
        }
    }

    @Test
    void testReusedRowReturnsNewId() {
        HeapArrayArchetypePool pool = pool();
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(0));
        pool.addEntity(1000, new CleanComponent[0]);
        pool.addEntity(2000, new CleanComponent[0]);
        pool.removeEntity(1000);
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(0));
        assertEquals(2000, pool.getEntityID(1));
        pool.addEntity(3000, new CleanComponent[0]);
        assertEquals(3000, pool.getEntityID(0));
        pool.removeEntity(2000);
        assertThrows(IllegalStateException.class, () -> pool.getEntityID(1));
    }
}
