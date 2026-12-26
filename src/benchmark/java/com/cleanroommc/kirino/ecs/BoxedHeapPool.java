package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.google.common.collect.ImmutableList;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.*;

final class BoxedHeapPool extends ArchetypeDataPool{

    @Override
    int getEntityRow(int entityID) {
        Integer row = entityDataIndexes.get(entityID);
        if (row == null) {
            throw new IllegalArgumentException("Unknown entity: " + entityID + ".");
        }

        return row;
    }

    private final int growStep;
    private final int shrinkStep;
    private final List<byte[]> bytePool = new ArrayList<>();
    private final List<short[]> shortPool = new ArrayList<>();
    private final List<int[]> intPool = new ArrayList<>();
    private final List<long[]> longPool = new ArrayList<>();
    private final List<float[]> floatPool = new ArrayList<>();
    private final List<double[]> doublePool = new ArrayList<>();
    private final List<boolean[]> booleanPool = new ArrayList<>();

    private static class ComDataLocation {

        private final int byteArrFrom;
        private final int byteArrTo;
        private final int shortArrFrom;
        private final int shortArrTo;
        private final int intArrFrom;
        private final int intArrTo;
        private final int longArrFrom;
        private final int longArrTo;
        private final int floatArrFrom;
        private final int floatArrTo;
        private final int doubleArrFrom;
        private final int doubleArrTo;
        private final int booleanArrFrom;
        private final int booleanArrTo;
        private final ImmutableList<FlattenedScalarType> order;

        private ComDataLocation(
                ImmutableList<FlattenedScalarType> order,
                int byteArrFrom,
                int byteArrTo,
                int shortArrFrom,
                int shortArrTo,
                int intArrFrom,
                int intArrTo,
                int longArrFrom,
                int longArrTo,
                int floatArrFrom,
                int floatArrTo,
                int doubleArrFrom,
                int doubleArrTo,
                int booleanArrFrom,
                int booleanArrTo) {

            this.byteArrFrom = byteArrFrom;
            this.byteArrTo = byteArrTo;
            this.shortArrFrom = shortArrFrom;
            this.shortArrTo = shortArrTo;
            this.intArrFrom = intArrFrom;
            this.intArrTo = intArrTo;
            this.longArrFrom = longArrFrom;
            this.longArrTo = longArrTo;
            this.floatArrFrom = floatArrFrom;
            this.floatArrTo = floatArrTo;
            this.doubleArrFrom = doubleArrFrom;
            this.doubleArrTo = doubleArrTo;
            this.booleanArrFrom = booleanArrFrom;
            this.booleanArrTo = booleanArrTo;
            this.order = order;
        }
    }

    private final Map<Class<? extends CleanComponent>, ComDataLocation> componentDataLocations = new HashMap<>();
    private final BiMap<Integer, Integer> entityDataIndexes = HashBiMap.create();

    private final List<Integer> freeIndexes = new ArrayList<>();
    private int indexCounter = 0;

    BoxedHeapPool(
            ComponentRegistry componentRegistry,
            List<Class<? extends CleanComponent>> components,
            int initSize,
            int growStep,
            int shrinkStep) {

        super(componentRegistry, components, initSize);
        this.growStep = growStep;
        this.shrinkStep = shrinkStep;

        int byteArrCount = 0;
        int shortArrCount = 0;
        int intArrCount = 0;
        int longArrCount = 0;
        int floatArrCount = 0;
        int doubleArrCount = 0;
        int booleanArrCount = 0;
        for (Class<? extends CleanComponent> clazz : components) {
            SchemaLayout layout = componentRegistry.getLayout(clazz);

            int byteArrFrom = byteArrCount;
            int shortArrFrom = shortArrCount;
            int intArrFrom = intArrCount;
            int longArrFrom = longArrCount;
            int floatArrFrom = floatArrCount;
            int doubleArrFrom =  doubleArrCount;
            int booleanArrFrom = booleanArrCount;
            List<FlattenedScalarType> order = new ArrayList<>();

            for (SchemaLayout.Column column : layout.columns()) {
                FlattenedScalarType flattenedScalarType = column.type();
                if (flattenedScalarType == FlattenedScalarType.BYTE) {
                    bytePool.add(new byte[initSize]);
                    byteArrCount++;
                } else if (flattenedScalarType == FlattenedScalarType.SHORT) {
                    shortPool.add(new short[initSize]);
                    shortArrCount++;
                } else if (flattenedScalarType == FlattenedScalarType.INT) {
                    intPool.add(new int[initSize]);
                    intArrCount++;
                } else if (flattenedScalarType == FlattenedScalarType.LONG) {
                    longPool.add(new long[initSize]);
                    longArrCount++;
                } else if (flattenedScalarType == FlattenedScalarType.FLOAT) {
                    floatPool.add(new float[initSize]);
                    floatArrCount++;
                } else if (flattenedScalarType == FlattenedScalarType.DOUBLE) {
                    doublePool.add(new double[initSize]);
                    doubleArrCount++;
                } else if (flattenedScalarType == FlattenedScalarType.BOOL) {
                    booleanPool.add(new boolean[initSize]);
                    booleanArrCount++;
                }

                order.add(flattenedScalarType);
            }

            int byteArrTo = byteArrCount;
            int shortArrTo = shortArrCount;
            int intArrTo = intArrCount;
            int longArrTo = longArrCount;
            int floatArrTo = floatArrCount;
            int doubleArrTo = doubleArrCount;
            int booleanArrTo = booleanArrCount;

            componentDataLocations.put(clazz, new ComDataLocation(ImmutableList.copyOf(order),
                    byteArrFrom, byteArrTo,
                    shortArrFrom, shortArrTo,
                    intArrFrom, intArrTo,
                    longArrFrom, longArrTo,
                    floatArrFrom, floatArrTo,
                    doubleArrFrom, doubleArrTo,
                    booleanArrFrom, booleanArrTo));
        }
    }

    @Override
    void addEntityFrom(int entityID, @NonNull ArchetypeDataPool source, @Nullable CleanComponent addition) {
        CleanComponent[] values = new CleanComponent[components.size()];
        for (int i = 0; i < values.length; i++) {
            Class<? extends CleanComponent> type = components.get(i);
            values[i] = addition != null && addition.getClass() == type ? addition : source.getComponent(entityID, type);
        }

        addEntity(entityID, values);
    }

    @Override
    boolean containsEntity(int entityID) {
        return entityDataIndexes.containsKey(entityID);
    }

    @Override
    @NonNull
    CleanComponent getComponent(int entityID, @NonNull Class<? extends @NonNull CleanComponent> component) {
        ComDataLocation location = Preconditions.checkNotNull(componentDataLocations.get(component));
        int index = Preconditions.checkNotNull(entityDataIndexes.get(entityID));

        String comName = Preconditions.checkNotNull(componentRegistry.getComponentName(component));
        int unitCount = componentRegistry.getLayout(comName).unitCount();

        int argIndex = 0;
        Object[] args = new Object[unitCount];

        int byteArrIndex = location.byteArrFrom;
        int shortArrIndex = location.shortArrFrom;
        int intArrIndex = location.intArrFrom;
        int longArrIndex = location.longArrFrom;
        int floatArrIndex = location.floatArrFrom;
        int doubleArrIndex = location.doubleArrFrom;
        int booleanArrIndex = location.booleanArrFrom;
        for (FlattenedScalarType flattenedScalarType : location.order) {
            if (flattenedScalarType == FlattenedScalarType.BYTE) {
                args[argIndex] = bytePool.get(byteArrIndex)[index];
                byteArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.SHORT) {
                args[argIndex] = shortPool.get(shortArrIndex)[index];
                shortArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.INT) {
                args[argIndex] = intPool.get(intArrIndex)[index];
                intArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.LONG) {
                args[argIndex] = longPool.get(longArrIndex)[index];
                longArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.FLOAT) {
                args[argIndex] = floatPool.get(floatArrIndex)[index];
                floatArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.DOUBLE) {
                args[argIndex] = doublePool.get(doubleArrIndex)[index];
                doubleArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.BOOL) {
                args[argIndex] = booleanPool.get(booleanArrIndex)[index];
                booleanArrIndex++;
            }

            argIndex++;
        }

        return Preconditions.checkNotNull(componentRegistry.newComponent(comName, args));
    }

    @Override
    void setComponent(int entityID, @NonNull CleanComponent component) {
        Object[] args = componentRegistry.flattenComponent(component);

        ComDataLocation location = Preconditions.checkNotNull(componentDataLocations.get(component.getClass()));
        int index = Preconditions.checkNotNull(entityDataIndexes.get(entityID));

        int argIndex = 0;
        int byteArrIndex = location.byteArrFrom;
        int shortArrIndex = location.shortArrFrom;
        int intArrIndex = location.intArrFrom;
        int longArrIndex = location.longArrFrom;
        int floatArrIndex = location.floatArrFrom;
        int doubleArrIndex = location.doubleArrFrom;
        int booleanArrIndex = location.booleanArrFrom;
        for (FlattenedScalarType flattenedScalarType : location.order) {
            if (flattenedScalarType == FlattenedScalarType.BYTE) {
                bytePool.get(byteArrIndex)[index] = (Byte) args[argIndex];
                byteArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.SHORT) {
                shortPool.get(shortArrIndex)[index] = (Short) args[argIndex];
                shortArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.INT) {
                intPool.get(intArrIndex)[index] = (Integer) args[argIndex];
                intArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.LONG) {
                longPool.get(longArrIndex)[index] = (Long) args[argIndex];
                longArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.FLOAT) {
                floatPool.get(floatArrIndex)[index] = (Float) args[argIndex];
                floatArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.DOUBLE) {
                doublePool.get(doubleArrIndex)[index] = (Double) args[argIndex];
                doubleArrIndex++;
            } else if (flattenedScalarType == FlattenedScalarType.BOOL) {
                booleanPool.get(booleanArrIndex)[index] = (Boolean) args[argIndex];
                booleanArrIndex++;
            }

            argIndex++;
        }
    }

    @Override
    void addEntity(int entityID, @NonNull CleanComponent @NonNull [] components) {
        int index;
        if (freeIndexes.isEmpty()) {
            if (indexCounter >= currentSize) {
                currentSize += growStep;
                bytePool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                shortPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                intPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                longPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                floatPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                doublePool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                booleanPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
            }

            index = indexCounter++;
        } else {
            index = freeIndexes.removeLast();
        }

        entityDataIndexes.put(entityID, index);

        for (Class<? extends CleanComponent> clazz : this.components) {
            CleanComponent component = Preconditions.checkNotNull(
                    Arrays.stream(components)
                            .filter(c -> c.getClass().equals(clazz))
                            .findFirst()
                            .orElse(null));

            Object[] args = componentRegistry.flattenComponent(component);
            ComDataLocation location = Preconditions.checkNotNull(componentDataLocations.get(clazz));

            int argIndex = 0;
            int byteArrIndex = location.byteArrFrom;
            int shortArrIndex = location.shortArrFrom;
            int intArrIndex = location.intArrFrom;
            int longArrIndex = location.longArrFrom;
            int floatArrIndex = location.floatArrFrom;
            int doubleArrIndex = location.doubleArrFrom;
            int booleanArrIndex = location.booleanArrFrom;
            for (FlattenedScalarType flattenedScalarType : location.order) {
                if (flattenedScalarType == FlattenedScalarType.BYTE) {
                    bytePool.get(byteArrIndex)[index] = (Byte) args[argIndex];
                    byteArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.SHORT) {
                    shortPool.get(shortArrIndex)[index] = (Short) args[argIndex];
                    shortArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.INT) {
                    intPool.get(intArrIndex)[index] = (Integer) args[argIndex];
                    intArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.LONG) {
                    longPool.get(longArrIndex)[index] = (Long) args[argIndex];
                    longArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.FLOAT) {
                    floatPool.get(floatArrIndex)[index] = (Float) args[argIndex];
                    floatArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.DOUBLE) {
                    doublePool.get(doubleArrIndex)[index] = (Double) args[argIndex];
                    doubleArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.BOOL) {
                    booleanPool.get(booleanArrIndex)[index] = (Boolean) args[argIndex];
                    booleanArrIndex++;
                }

                argIndex++;
            }
        }
    }

    @Override
    void removeEntity(int entityID) {
        int index = Preconditions.checkNotNull(entityDataIndexes.remove(entityID));
        if (index == indexCounter - 1) {
            indexCounter--;
            List<Integer> freeIndexesToRemove = new ArrayList<>();
            while (freeIndexes.contains(indexCounter - 1)) {
                freeIndexesToRemove.add(--indexCounter);
            }

            for (Integer freeIndex : freeIndexesToRemove) {
                freeIndexes.remove(freeIndex);
            }

            if (indexCounter + shrinkStep <= currentSize) {
                if (currentSize - shrinkStep >= initSize) {
                    currentSize -= shrinkStep;
                    bytePool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                    shortPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                    intPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                    longPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                    floatPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                    doublePool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                    booleanPool.replaceAll(original -> Arrays.copyOf(original, currentSize));
                }
            }
        } else {
            freeIndexes.add(index);
        }
    }

    @Override
    @NonNull
    PrimitiveArray getArray(
            @NonNull Class<? extends @NonNull CleanComponent> component,
            @NonNull String @NonNull ... fieldAccessChain) {

        return getArray(component, componentRegistry.getLayout(component).resolve(fieldAccessChain));
    }

    @Override
    @NonNull
    PrimitiveArray getArray(
            @NonNull Class<? extends @NonNull CleanComponent> component,
            SchemaLayout.@NonNull Column column) {

        SchemaLayout layout = componentRegistry.getLayout(component);
        if (column.ordinal() >= layout.unitCount() || layout.columns().get(column.ordinal()) != column) {
            throw new IllegalArgumentException("Column doesn't belong to component " + component.getName() + ".");
        }

        ComDataLocation location = componentDataLocations.get(component);
        if (location == null) {
            throw new IllegalArgumentException("Component isn't stored in this archetype: " + component.getName() + ".");
        }

        int index = column.typeIndex();
        return switch (column.type()) {
            case BYTE -> new HeapArrayColumn(bytePool.get(location.byteArrFrom + index));
            case SHORT -> new HeapArrayColumn(shortPool.get(location.shortArrFrom + index));
            case INT -> new HeapArrayColumn(intPool.get(location.intArrFrom + index));
            case LONG -> new HeapArrayColumn(longPool.get(location.longArrFrom + index));
            case FLOAT -> new HeapArrayColumn(floatPool.get(location.floatArrFrom + index));
            case DOUBLE -> new HeapArrayColumn(doublePool.get(location.doubleArrFrom + index));
            case BOOL -> new HeapArrayColumn(booleanPool.get(location.booleanArrFrom + index));
        };
    }

    @Override
    @NonNull
    PoolRows getRows() {
        PoolRows rows = new PoolRows(indexCounter);
        rows.limit = indexCounter;
        for (int row : freeIndexes) {
            rows.release(row);
        }

        return rows;
    }

    ArrayRange getArrayRange() {
        return new ArrayRange(0, indexCounter, new HashSet<>(freeIndexes));
    }

    @Override
    int getEntityID(int index) {
        Integer entityID = entityDataIndexes.inverse().get(index);
        if (entityID == null) {
            throw new IllegalStateException("No entity at \"index\"=" + index + ".");
        }

        return entityID;
    }

    @Override
    @NonNull
    String getSnapshot() {
        int snapshotLength = Math.min(currentSize, 10);

        StringBuilder builder = new StringBuilder();
        builder.append("\n=====").append(getClass().getSimpleName()).append(" Snapshot=====\n");
        int i = 0;
        for (Class<? extends CleanComponent> clazz : components) {
            ComDataLocation location = Preconditions.checkNotNull(componentDataLocations.get(clazz));
            builder.append("[").append(i++).append("] ")
                    .append("Component name: ").append(componentRegistry.getComponentName(clazz))
                    .append("; Component class: ").append(clazz.getName()).append("\n");

            int byteArrIndex = location.byteArrFrom;
            int shortArrIndex = location.shortArrFrom;
            int intArrIndex = location.intArrFrom;
            int longArrIndex = location.longArrFrom;
            int floatArrIndex = location.floatArrFrom;
            int doubleArrIndex = location.doubleArrFrom;
            int booleanArrIndex = location.booleanArrFrom;
            int j = 0;
            for (FlattenedScalarType flattenedScalarType : location.order) {
                builder.append("  [").append(j++).append(" ").append(flattenedScalarType).append("] ");
                if (flattenedScalarType == FlattenedScalarType.BYTE) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(bytePool.get(byteArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    byteArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.SHORT) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(shortPool.get(shortArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    shortArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.INT) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(intPool.get(intArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    intArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.LONG) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(longPool.get(longArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    longArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.FLOAT) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(floatPool.get(floatArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    floatArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.DOUBLE) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(doublePool.get(doubleArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    doubleArrIndex++;
                } else if (flattenedScalarType == FlattenedScalarType.BOOL) {
                    for (int k = 0; k < snapshotLength; k++) {
                        builder.append(booleanPool.get(booleanArrIndex)[k]);
                        if (k != snapshotLength - 1) {
                            builder.append(", ");
                        }
                    }

                    booleanArrIndex++;
                }

                builder.append("\n");
            }
        }

        return builder.toString();
    }
}
