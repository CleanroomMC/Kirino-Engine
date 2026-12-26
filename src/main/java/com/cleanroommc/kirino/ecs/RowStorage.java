package com.cleanroommc.kirino.ecs;

/**
 * Each column or packed group owns one allocation, transfers require identical
 * layouts, and resizes install replacements only after all allocations succeed.
 */
interface RowStorage {

    void copyTo(int sourceRow, RowStorage destination, int targetRow);

    Object resizedStorage(int length);

    void replaceStorage(Object replacement, int length);

    Object detachStorage();

    static void resizeAll(RowStorage[] storage, int length) {
        Object[] replacements = new Object[storage.length];
        for (int i = 0; i < storage.length; i++) {
            replacements[i] = storage[i].resizedStorage(length);
        }

        for (int i = 0; i < storage.length; i++) {
            storage[i].replaceStorage(replacements[i], length);
        }
    }
}
