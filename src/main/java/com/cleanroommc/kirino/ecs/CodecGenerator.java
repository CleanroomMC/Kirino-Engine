package com.cleanroommc.kirino.ecs;

import com.google.common.base.Preconditions;

import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.*;
import java.util.function.Consumer;

import static java.lang.classfile.ClassFile.*;
import static java.lang.constant.ConstantDescs.*;
import static java.lang.constant.MethodTypeDesc.of;

final class CodecGenerator {

    private enum Storage {
        COLUMNS,
        PACKED,
        FLAT
    }

    private record Helper(String name, MethodTypeDesc type) {

        void invoke(CodeBuilder code) {
            code.invokestatic(OWNER, name, type);
        }

        void forward(CodeBuilder code, MethodTypeDesc source, int start) {
            for (int i = 0; i < type.parameterCount(); i++) {
                ClassDesc parameter = type.parameterType(i);
                code.loadLocal(TypeKind.from(parameter), start + i);
                if (!source.parameterType(i).equals(parameter)) {
                    code.checkcast(parameter);
                }
            }

            invoke(code);
        }
    }

    private static ClassDesc descriptor(Class<?> type) {
        return type.describeConstable().orElseThrow();
    }

    private static final int MAX_OPERATIONS = 24;
    private static final ClassDesc OWNER = ClassDesc.of(CodecGenerator.class.getPackageName(), "CompiledCodec");
    private static final ClassDesc CODEC = descriptor(GeneratedCodec.class);
    private static final ClassDesc BINDING = descriptor(ColumnBinding.class);
    private static final ClassDesc VALUES = descriptor(PrimitiveValues.class);
    private static final ClassDesc LAYOUT = descriptor(SchemaLayout.class);
    private static final ClassDesc HANDLES = descriptor(Deque.class);
    private static final MethodTypeDesc VALIDATE = of(CD_void, CD_Object);
    private static final MethodTypeDesc VALIDATE_VALUES = of(CD_void, CD_Object.arrayType(), LAYOUT);
    private static final MethodTypeDesc CHECK_VALUES = of(CD_void, CD_Object.arrayType(), LAYOUT, CD_int, CD_int, CD_Class);
    private static final MethodTypeDesc CHECK_REFERENCE = of(CD_void, CD_Object, CD_String);
    private static final MethodTypeDesc CONSTRUCTOR_FAILURE = of(descriptor(IllegalStateException.class), CD_Throwable, CD_String);

    private final Map<MethodHandle, String> fields = new LinkedHashMap<>();
    private final Map<SchemaLayout, Helper> constructors = new IdentityHashMap<>();
    private final Map<SchemaLayout, Helper> validators = new IdentityHashMap<>();
    private final AccessHandlePool handles;
    private final PackedStorageBackend packedBackend;
    private final int[] groupSlots;
    private final int[] byteOffsets;
    private final ClassBuilder builder;
    private int methodCount;

    private CodecGenerator(
            SchemaLayout layout,
            AccessHandlePool handles,
            PackedStorageBackend packedBackend,
            ClassBuilder builder) {

        this.handles = handles;
        this.packedBackend = packedBackend;
        this.builder = builder;
        groupSlots = new int[layout.unitCount()];
        byteOffsets = new int[layout.unitCount()];
        Arrays.fill(groupSlots, PackedLayout.UNPACKED);

        for (int slot = 0; slot < layout.packedLayouts().size(); slot++) {
            PackedLayout group = layout.packedLayouts().get(slot);
            for (PackedLayout.Field field : group.fields()) {
                int ordinal = field.column().ordinal();
                groupSlots[ordinal] = slot;
                byteOffsets[ordinal] = field.offset();
            }
        }
    }

    static GeneratedCodec generate(SchemaLayout layout, AccessHandlePool handles, PackedStorageBackend packedBackend) {
        Deque<MethodHandle> constants = new LinkedList<>();
        byte[] bytes = ClassFile.of().build(OWNER, builder -> {
            CodecGenerator generator = new CodecGenerator(layout, handles, packedBackend, builder);
            generator.build(layout);
            constants.addAll(generator.fields.keySet());
        });

        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup().defineHiddenClassWithClassData(bytes, constants, true);
            MethodHandle constructor = lookup.findConstructor(lookup.lookupClass(), MethodType.methodType(void.class))
                    .asType(MethodType.methodType(GeneratedCodec.class));
            return (GeneratedCodec) constructor.invokeExact();
        } catch (Error error) {
            throw error;
        } catch (Throwable failure) {
            throw new IllegalStateException("Cannot initialize codec for \"" + layout.name() + "\".", failure);
        }
    }

    private void build(SchemaLayout layout) {
        builder.withFlags(ACC_FINAL | ACC_SUPER).withInterfaceSymbols(CODEC);
        builder.withMethodBody(INIT_NAME, MTD_void, 0, code ->
                code.aload(0).invokespecial(CD_Object, INIT_NAME, MTD_void).return_());

        emitEntry("validate", VALIDATE, validator(layout));
        emitEntry("validateValues", VALIDATE_VALUES, valueValidator(layout));

        Transfer writer = new Transfer(false);
        writer.emit("write", layout, Storage.COLUMNS);
        writer.emit("flatten", layout, Storage.FLAT);

        Transfer reader = new Transfer(true);
        reader.emit("read", layout, Storage.COLUMNS);
        reader.emit("create", layout, Storage.FLAT);

        for (String field : fields.values()) {
            builder.withField(field, CD_MethodHandle, ACC_PRIVATE | ACC_STATIC | ACC_FINAL);
        }

        builder.withMethodBody(CLASS_INIT_NAME, MTD_void, ACC_STATIC, code -> {
            code.invokestatic(CD_MethodHandles, "lookup", of(CD_MethodHandles_Lookup))
                    .ldc("_").ldc(HANDLES)
                    .invokestatic(CD_MethodHandles, "classData", of(CD_Object, CD_MethodHandles_Lookup, CD_String, CD_Class))
                    .checkcast(HANDLES).astore(0);

            for (String field : fields.values()) {
                code.aload(0).invokeinterface(HANDLES, "removeFirst", of(CD_Object))
                        .checkcast(CD_MethodHandle).putstatic(OWNER, field, CD_MethodHandle);
            }

            code.return_();
        });
    }

    private void emitEntry(String name, MethodTypeDesc type, Helper method) {
        builder.withMethodBody(name, type, ACC_PUBLIC, code -> {
            method.forward(code, type, 1);
            code.return_();
        });
    }

    private Helper constructor(SchemaLayout layout) {
        return constructors.computeIfAbsent(layout, key -> {
            MethodHandle handle = handles.resolve(key).constructor();
            String name = "construct" + methodCount++;
            MethodTypeDesc type = handle.type().describeConstable().orElseThrow();
            builder.withMethodBody(name, type, ACC_PRIVATE | ACC_STATIC, code -> code.trying(body -> {
                loadHandle(body, handle);
                invokeExact(body, handle);
                body.areturn();
            }, catches -> catches.catchingAll(failure -> failure.ldc(key.javaClass().getName())
                    .invokestatic(CODEC, "constructorFailure", CONSTRUCTOR_FAILURE, true).athrow())));
            return new Helper(name, type);
        });
    }

    private Helper validator(SchemaLayout layout) {
        Helper existing = validators.get(layout);
        if (existing != null) {
            return existing;
        }

        List<Consumer<CodeBuilder>> checks = new ArrayList<>();
        AccessHandlePool.Access access = handles.resolve(layout);
        for (int i = 0; i < layout.members().size(); i++) {
            MethodHandle reference = access.members().get(i).reference();
            if (reference == null) {
                continue;
            }

            SchemaLayout.Member member = layout.members().get(i);
            Helper nested = member.nested() == null ? null : validator(member.nested());
            String message = "Null field \"" + layout.name() + "." + member.name() + "\".";
            checks.add(code -> {
                emitGetter(code, reference);
                if (nested != null) {
                    code.dup();
                }

                code.ldc(message).invokestatic(CODEC, "checkReference", CHECK_REFERENCE, true);
                if (nested != null) {
                    nested.invoke(code);
                }
            });
        }

        Helper method = defineHelper("validate", of(CD_void, descriptor(access.receiver())), checks);
        validators.put(layout, method);
        return method;
    }

    private Helper valueValidator(SchemaLayout layout) {
        List<Consumer<CodeBuilder>> checks = new ArrayList<>();
        SchemaLayout.Column[] columns = layout.columns().elements();
        int index = 0;
        while (index < columns.length) {
            int first = index;
            FlattenedScalarType type = columns[first].type();
            while (index < columns.length && columns[index].type() == type) {
                index++;
            }

            int end = index;
            checks.add(code -> code.aload(0).aload(1).loadConstant(first).loadConstant(end)
                    .ldc(descriptor(type.boxedClass)).invokestatic(CODEC, "checkValues", CHECK_VALUES, true));
        }

        return defineHelper("validateValues", VALIDATE_VALUES, checks);
    }

    private void emitGetter(CodeBuilder code, MethodHandle getter) {
        loadHandle(code, getter);
        code.aload(0);
        invokeExact(code, getter);
    }

    private void loadHandle(CodeBuilder code, MethodHandle handle) {
        String field = fields.computeIfAbsent(handle, key -> "handle" + fields.size());
        code.getstatic(OWNER, field, CD_MethodHandle);
    }

    private static void invokeExact(CodeBuilder code, MethodHandle handle) {
        code.invokevirtual(CD_MethodHandle, "invokeExact", handle.type().describeConstable().orElseThrow());
    }

    private Helper defineHelper(String prefix, MethodTypeDesc type, List<Consumer<CodeBuilder>> operations) {
        if (operations.size() > MAX_OPERATIONS) {
            List<Consumer<CodeBuilder>> calls = new ArrayList<>();
            for (int start = 0; start < operations.size(); start += MAX_OPERATIONS) {
                int end = Math.min(start + MAX_OPERATIONS, operations.size());
                Helper part = defineHelper(prefix, type, operations.subList(start, end));
                calls.add(code -> part.forward(code, type, 0));
            }

            return defineHelper(prefix, type, calls);
        }

        String name = prefix + methodCount++;
        builder.withMethodBody(name, type, ACC_PRIVATE | ACC_STATIC, code -> {
            for (Consumer<CodeBuilder> operation : operations) {
                operation.accept(code);
            }

            code.return_();
        });
        return new Helper(name, type);
    }

    private final class Transfer {

        private final boolean reading;
        private final Map<SchemaLayout, Helper> packed = new IdentityHashMap<>();
        private final Map<SchemaLayout, Helper> flat = new IdentityHashMap<>();

        private Transfer(boolean reading) {
            this.reading = reading;
        }

        private void emit(String name, SchemaLayout layout, Storage storage) {
            Helper method = compile(layout, 0, storage);
            if (!reading) {
                emitEntry(name, signature(storage, CD_Object), method);
                return;
            }

            ClassDesc source = storage == Storage.FLAT ? VALUES : BINDING;
            Helper constructor = constructor(layout);
            builder.withMethodBody(name, of(CD_Object, source, CD_int), ACC_PUBLIC, code -> {
                constructor.invoke(code);
                code.dup().aload(1);
                if (storage == Storage.FLAT) {
                    code.iconst_0();
                }

                code.iload(2);
                method.invoke(code);
                code.areturn();
            });
        }

        private Helper compile(SchemaLayout layout, int first, Storage storage) {
            Map<SchemaLayout, Helper> cache = switch (storage) {
                case COLUMNS -> null;
                case PACKED -> packed;
                case FLAT -> flat;
            };
            Helper cached = cache == null ? null : cache.get(layout);
            if (cached != null) {
                return cached;
            }

            AccessHandlePool.Access access = handles.resolve(layout);
            ClassDesc receiver = descriptor(access.receiver());
            List<Consumer<CodeBuilder>> operations = new ArrayList<>();
            Map<Integer, List<Consumer<CodeBuilder>>> groups = new LinkedHashMap<>();
            int byteBase = storage == Storage.PACKED && layout.unitCount() > 0 ? byteOffsets[first] : 0;
            for (int i = 0; i < layout.members().size(); i++) {
                SchemaLayout.Member member = layout.members().get(i);
                int ordinal = first + member.firstOrdinal();
                int group = groupSlot(storage, ordinal, member.unitCount());
                if (reading && !groups.isEmpty() && !groups.containsKey(group)) {
                    emitGroups(receiver, operations, groups);
                }

                AccessHandlePool.Member field = access.members().get(i);
                if (group == PackedLayout.UNPACKED) {
                    operations.add(compileMember(member, field, storage, ordinal, byteBase));
                } else {
                    groups.computeIfAbsent(group, key -> new ArrayList<>())
                            .add(compileMember(member, field, Storage.PACKED, ordinal, byteBase));
                }
            }

            emitGroups(receiver, operations, groups);
            Helper method = defineHelper(reading ? "read" : "write", signature(storage, receiver), operations);
            if (cache != null) {
                cache.put(layout, method);
            }

            return method;
        }

        private MethodTypeDesc signature(Storage storage, ClassDesc receiver) {
            return switch (storage) {
                case COLUMNS -> of(CD_void, receiver, BINDING, CD_int);
                case PACKED -> of(CD_void, receiver, packedBackend.storageType(), CD_int);
                case FLAT -> of(CD_void, receiver, VALUES, CD_int, CD_int);
            };
        }

        private int groupSlot(Storage storage, int first, int count) {
            if (storage != Storage.COLUMNS || count == 0) {
                return PackedLayout.UNPACKED;
            }

            int group = groupSlots[first];
            for (int i = first + 1; i < first + count; i++) {
                if (groupSlots[i] != group) {
                    return PackedLayout.UNPACKED;
                }
            }

            return group;
        }

        private void emitGroups(
                ClassDesc receiver,
                List<Consumer<CodeBuilder>> operations,
                Map<Integer, List<Consumer<CodeBuilder>>> groups) {

            groups.forEach((group, fields) -> {
                String prefix = reading ? "readGroup" : "writeGroup";
                Helper method = defineHelper(prefix, signature(Storage.PACKED, receiver), fields);
                operations.add(code -> {
                    packedBackend.emitGroupArguments(code, group);
                    method.invoke(code);
                });
            });
            groups.clear();
        }

        private Consumer<CodeBuilder> compileMember(
                SchemaLayout.Member member,
                AccessHandlePool.Member field,
                Storage storage,
                int ordinal,
                int byteBase) {

            int offset = switch (storage) {
                case COLUMNS -> ordinal;
                case FLAT -> member.firstOrdinal();
                case PACKED -> member.unitCount() == 0 ? 0 : byteOffsets[ordinal] - byteBase;
            };

            SchemaLayout nested = member.nested();
            if (nested == null) {
                ScalarType type = member.definition().requireScalarType();
                return code -> emitScalar(code, field, type, storage, offset);
            }

            Helper child = compile(nested, ordinal, storage);
            Helper constructor = reading ? constructor(nested) : null;
            return code -> {
                if (constructor != null) {
                    loadHandle(code, field.setter());
                    code.aload(0);
                    constructor.invoke(code);
                    code.dup();
                } else {
                    emitGetter(code, field.getter());
                }

                if (storage == Storage.COLUMNS) {
                    code.aload(1).iload(2);
                } else {
                    emitAddress(code, storage, offset);
                }

                child.invoke(code);
                if (constructor != null) {
                    invokeExact(code, field.setter());
                }
            };
        }

        private void emitScalar(
                CodeBuilder code,
                AccessHandlePool.Member field,
                ScalarType type,
                Storage storage,
                int offset) {

            FlattenedScalarType primitive = type.primitiveType;
            int stride = storage == Storage.PACKED ? primitive.bytes : 1;
            if (reading) {
                loadHandle(code, field.setter());
                code.aload(0);
                if (type.isSingular()) {
                    emitAddress(code, storage, offset);
                    emitAccess(code, storage, primitive);
                } else {
                    ClassDesc owner = descriptor(type.clazz);
                    code.new_(owner).dup();
                    for (int i = 0; i < type.unitCount; i++) {
                        emitAddress(code, storage, offset + i * stride);
                        emitAccess(code, storage, primitive);
                    }

                    ClassDesc[] parameters = new ClassDesc[type.unitCount];
                    Arrays.fill(parameters, descriptor(primitive.clazz));
                    code.invokespecial(owner, INIT_NAME, of(CD_void, parameters));
                }

                invokeExact(code, field.setter());
                return;
            }

            if (type.isSingular()) {
                emitAddress(code, storage, offset);
                emitGetter(code, field.getter());
                emitAccess(code, storage, primitive);
                return;
            }

            ClassDesc owner = descriptor(type.clazz);
            ClassDesc element = descriptor(primitive.clazz);
            int value = code.allocateLocal(TypeKind.REFERENCE);
            emitGetter(code, field.getter());
            code.astore(value);
            for (String name : Preconditions.checkNotNull(type.fieldNames)) {
                int index = type.ordinalOffsetOfField(name);
                emitAddress(code, storage, offset + index * stride);
                code.aload(value);
                if (type == ScalarType.MAT3 || type == ScalarType.MAT4) {
                    int dimension = type == ScalarType.MAT3 ? 3 : 4;
                    code.loadConstant(index / dimension).loadConstant(index % dimension)
                            .invokevirtual(owner, "get", of(element, CD_int, CD_int));
                } else {
                    code.getfield(owner, name, element);
                }

                emitAccess(code, storage, primitive);
            }
        }

        private static void emitAddress(CodeBuilder code, Storage storage, int offset) {
            code.aload(1);
            if (storage == Storage.COLUMNS) {
                code.loadConstant(offset).iload(2);
                return;
            }

            code.iload(2);
            if (offset != 0) {
                code.loadConstant(offset).iadd();
            }

            if (storage == Storage.FLAT) {
                code.iload(3);
            }
        }

        private void emitAccess(CodeBuilder code, Storage storage, FlattenedScalarType type) {
            if (storage == Storage.PACKED) {
                if (reading) {
                    packedBackend.emitLoad(code, type);
                } else {
                    packedBackend.emitStore(code, type);
                }

                return;
            }

            ClassDesc primitive = descriptor(type.clazz);
            String name = (reading ? "get" : "set") + type.accessorSuffix;
            MethodTypeDesc method = reading ? of(primitive, CD_int, CD_int) : of(CD_void, CD_int, CD_int, primitive);
            if (storage == Storage.COLUMNS) {
                code.invokevirtual(BINDING, name, method);
            } else {
                code.invokeinterface(VALUES, name, method);
            }
        }
    }
}
