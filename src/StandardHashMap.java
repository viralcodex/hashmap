
public class StandardHashMap<K, V> {
    static final int DEFAULT_CAPACITY = 16;
    static final float LOAD_FACTOR = 0.75f;

    // states for the hashmap entries
    static final byte EMPTY = 0;
    static final byte OCCUPIED = 1;
    static final byte DELETED = 2;

    // internal variables for the hashmap
    private int capacity;
    private int size;
    private int threshold;

    // main storage for the hashmap
    private Object[] keys;
    private Object[] values;
    private byte[] states; // empty, occupied, deleted

    public StandardHashMap() {
        this(DEFAULT_CAPACITY);
    }

    public StandardHashMap(int initialCapacity) {
        this.capacity = nextPowerOfTwo(Math.max(initialCapacity, DEFAULT_CAPACITY));
        this.size = 0;
        this.threshold = (int) (capacity * LOAD_FACTOR);
        this.keys = new Object[capacity];
        this.values = new Object[capacity];
        this.states = new byte[capacity];
    }

    public V put(K key, V value) {
        if (key == null || value == null) {
            throw new IllegalArgumentException("Null keys or values are not allowed");
        }

        if (size >= threshold) {
            resize(capacity * 2);
        }

        int hash = spreadHash(key);
        int index = indexFor(hash);
        int firstDeleted = -1;

        while (true) {
            if (states[index] == EMPTY) {
                int insertAt = (firstDeleted != -1) ? firstDeleted : index;
                keys[insertAt] = key;
                values[insertAt] = value;
                states[insertAt] = OCCUPIED;
                size++;
                return null; // new entry
            }

            if (states[index] == DELETED) {
                if (firstDeleted == -1) {
                    firstDeleted = index;
                }
            } else {
                if (equalsKey(keys[index], key)) {
                    V old = (V) values[index];
                    values[index] = value;
                    return old; // updated existing entry
                }
            }
            index = nextIndex(index); // keep probing
        }
    }

    public V get(K key) {
        if (key == null) {
            throw new IllegalArgumentException("Null keys are not allowed");
        }

        int hash = spreadHash(key);
        int index = indexFor(hash);

        while (true) {
            if (states[index] == EMPTY) {
                return null;
            }
            if (states[index] == OCCUPIED && equalsKey(keys[index], key)) {
                return (V) values[index];
            }
            // if DELETED or OCCUPIED-different-key, keep probing
            index = nextIndex(index);
        }
    }

    public V remove(K key) {
        if(key == null) {
            throw new IllegalArgumentException("Null keys are not allowed");
        }
        int hash = spreadHash(key);
        int index = indexFor(hash);

        while (true) {
            if (states[index] == EMPTY) {
                return null; // not found
            }

            if (states[index] == OCCUPIED && equalsKey(keys[index], key)) {
                V old = (V) values[index];
                keys[index] = null;
                values[index] = null;
                states[index] = DELETED;
                size--;
                return old; // removed entry
            }
            index = nextIndex(index); // keep probing
        }
    }

    public int size() {
        return size;
    }

    public boolean containsKey(K key) {
        return get(key) != null;
    }

    private boolean equalsKey(Object a, Object b) {
        // if (a == b)
        //     return true;
        // if (a == null || b == null)
        //     return false;
        return a.equals(b);
    }

    private void resize(int newCapacity) {
        Object[] oldKeys = keys;
        Object[] oldValues = values;
        byte[] oldStates = states;
        int oldCapacity = capacity;

        this.capacity = nextPowerOfTwo(newCapacity);
        this.threshold = (int) (capacity * LOAD_FACTOR);
        this.keys = new Object[capacity];
        this.values = new Object[capacity];
        this.states = new byte[capacity];
        this.size = 0;

        // put in new table
        for (int i = 0; i < oldCapacity; i++) {
            if (oldStates[i] == OCCUPIED) {
                put((K) oldKeys[i], (V) oldValues[i]); // put will rehash and place in new table
            }
        }
    }

    private int spreadHash(Object key) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        return h;
    }

    private int indexFor(int hash) {
        return hash & (capacity - 1);
    }

    private int nextIndex(int currentIndex) {
        return (currentIndex + 1) & (capacity - 1); // linear probing
    }

    private int nextPowerOfTwo(int n) {
        int power = 1;
        while (power < n) {
            power <<= 1;
        }
        return power;
    }
}
