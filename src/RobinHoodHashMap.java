public class RobinHoodHashMap<K, V> {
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
    private int deletedCount; // to track the number of deleted entries for potential resizing

    // main storage for the hashmap
    private Object[] keys;
    private Object[] values;
    private int[] hashes;
    private byte[] states; // empty, occupied, deleted

    
    public RobinHoodHashMap() {
        this(DEFAULT_CAPACITY);
    }

    public RobinHoodHashMap(int initialCapacity) {
        this.capacity = nextPowerOfTwo(Math.max(initialCapacity, DEFAULT_CAPACITY));
        this.size = 0;
        this.threshold = (int) (capacity * LOAD_FACTOR);
        this.keys = new Object[capacity];
        this.values = new Object[capacity];
        this.hashes = new int[capacity];
        this.states = new byte[capacity];
    }

    public V put(K key, V value) {
        if (key == null || value == null) {
            throw new IllegalArgumentException("Null keys or values are not allowed");
        }

        if (deletedCount > size / 2) {
            resize(capacity);
        }

        if (size >= threshold) {
            resize(capacity * 2);
        }

        int hash = spreadHash(key);
        int home = indexFor(hash);
        int index = home;
        int incomingProbeCount = 0;

        K incomingKey = key;
        V incomingValue = value;
        int incomingHash = hash;

        int firstDeleted = -1;
        int probes = 0;

        while (probes < capacity) {
            if (states[index] == EMPTY) {
                int insertAt = (firstDeleted != -1) ? firstDeleted : index;
                keys[insertAt] = incomingKey;
                values[insertAt] = incomingValue;
                hashes[insertAt] = incomingHash;
                states[insertAt] = OCCUPIED;
                if (firstDeleted != -1) {
                    deletedCount--;
                }
                size++;
                return null; // new entry
            }

            if (states[index] == DELETED) {
                if (firstDeleted == -1) {
                    firstDeleted = index;
                }
            } else {
                if (equalsKey(keys[index], incomingKey)) {
                    V old = (V) values[index];
                    values[index] = incomingValue;
                    return old; // update existing
                }

                int existingHome = indexFor(hashes[index]);
                int existingProbeCount = probeCount(existingHome, index);

                // If the incoming entry has probed more times than the existing entry, we "steal" the slot and continue inserting the displaced entry further down the probe sequence. This is the core idea of Robin Hood hashing.
                if (incomingProbeCount > existingProbeCount) {
                    K displacedKey = (K) keys[index];
                    V displacedValue = (V) values[index];
                    int displacedHash = hashes[index];

                    keys[index] = incomingKey;
                    values[index] = incomingValue;
                    hashes[index] = incomingHash;
                    states[index] = OCCUPIED;

                    incomingKey = displacedKey;
                    incomingValue = displacedValue;
                    incomingHash = displacedHash;
                    incomingProbeCount = existingProbeCount;

                    firstDeleted = -1; // reset firstDeleted since we just occupied this slot
                }
            }

            index = nextIndex(index);
            incomingProbeCount++;
            probes++;
        }
        resize(capacity * 2);
        return put(incomingKey, incomingValue);
    }

    public V get(K key)
    {
       if(key == null) {
            throw new IllegalArgumentException("Null keys are not allowed");
        }

        int home = indexFor(spreadHash(key));
        int index = home;
        int distance = 0;
        int probes = 0;

        while(probes < capacity)
        {
            if(states[index] == EMPTY)
            {
                return null;
            }

            if(states[index] == OCCUPIED)
            {
                if(equalsKey(keys[index], key))
                {
                    return (V) values[index];
                }
                int existingHome = indexFor(hashes[index]);
                int existingDistance = probeCount(existingHome, index);
                if (deletedCount == 0 && existingDistance < distance) { // only safe/useful when probe ordering is clean (no tombstones)
                    return null;
                }
            }
            // if DELETED or OCCUPIED-different-key, keep probing
            index = nextIndex(index);
            distance++;
            probes++;
        }
        return null;
    }

    public V remove(K key) {
        if(key == null) {
            throw new IllegalArgumentException("Null keys are not allowed");
        }

        int index = indexFor(spreadHash(key));
        int probes = 0;

        while(probes < capacity)
        {
            if(states[index] == EMPTY)
            {
                return null;
            }

            if(states[index] == OCCUPIED && equalsKey(keys[index], key))
            {
                V old = (V) values[index];
                // backwardShiftDelete(index);
                keys[index] = null;
                values[index] = null;
                hashes[index] = 0;
                states[index] = DELETED;
                deletedCount++;
                size--;
                return old;
            }
            // if DELETED or OCCUPIED-different-key, keep probing
            index = nextIndex(index);
            probes++;
        }
        return null; //not found
    }

    public int size() {
        return size;
    }

    public boolean containsKey(K key) {
        return get(key) != null;
    }

    // private void backwardShiftDelete(int deleteIndex) {
    //     int current = deleteIndex;
    //     int next = nextIndex(current);

    //     while (states[next] == OCCUPIED) {
    //         int nextHome = indexFor(hashes[next]);
    //         int nextProbeCount = probeCount(nextHome, next);

    //         if (nextProbeCount == 0) {
    //             break;
    //         }

    //         keys[current] = keys[next];
    //         values[current] = values[next];
    //         hashes[current] = hashes[next];
    //         states[current] = OCCUPIED;

    //         current = next;
    //         next = nextIndex(next);
    //     }

    //     keys[current] = null;
    //     values[current] = null;
    //     hashes[current] = 0;
    //     states[current] = EMPTY;
    // }

    private void resize(int newCapacity) {
        Object[] oldKeys = keys;
        Object[] oldValues = values;
        byte[] oldStates = states;
        int oldCapacity = capacity;

        capacity = nextPowerOfTwo(newCapacity);
        threshold = (int) (capacity * LOAD_FACTOR);
        keys = new Object[capacity];
        values = new Object[capacity];
        hashes = new int[capacity];
        states = new byte[capacity];
        size = 0;
        deletedCount = 0;

        //copy old entries to new arrays
        for(int i = 0; i < oldCapacity; i++) {
            if(oldStates[i] == OCCUPIED) {
                put((K) oldKeys[i], (V) oldValues[i]);
            }
        }
    }

    private int spreadHash(Object key) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        return h;
    }

    private int nextIndex(int idx) {
        return (idx + 1) & (capacity - 1);
    }

    private int indexFor(int hash) {
        return hash & (capacity - 1); // this is the same as hash % capacity but faster since capacity is a power of two
    }

    private boolean equalsKey(Object k1, Object k2) {
        if (k1 == k2)
            return true;
        if (k1 == null || k2 == null)
            return false;
        return k1.equals(k2);
    }

    private int probeCount(int home, int current) {
        return (current - home + capacity) & (capacity - 1); // this is the same as (current - home + capacity) % capacity but faster since capacity is a power of two
    }

    private int nextPowerOfTwo(int n) {
        int power = 1;
        while (power < n) {
            power <<= 1;
        }
        return power;
    }
}
