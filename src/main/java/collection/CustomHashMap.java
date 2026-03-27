package collection;

import java.util.*;

public class CustomHashMap<K, V> {

    private Node<K, V>[] storage;
    private int size;
    private int capacity;

    private static final int DEFAULT_CAPACITY = 16;
    private static final float LOAD_FACTOR = 0.75f;
    private static final int TREE_LIMIT = 8;
    private static final int MIN_TREE_CAP = 64;

    public CustomHashMap() {
        this(DEFAULT_CAPACITY);
    }

    @SuppressWarnings("unchecked")
    public CustomHashMap(int capacity) {
        this.capacity = capacity;
        this.storage = (Node<K, V>[]) new Node[capacity];
    }

    public int getSize() {
        return size;
    }

    public int getCapacity() {
        return capacity;
    }

    public Node<K, V>[] getStorage() {
        return storage;
    }

    public int spread(int h) {
        return h ^ (h >>> 16);
    }

    private int hash(Object key) {
        return key == null ? 0 : spread(key.hashCode());
    }

    private boolean equalsKey(Node<K, V> node, Object key, int hash) {
        return node.hash == hash && Objects.equals(node.key, key);
    }

    public V put(K key, V value) {
        int hash = hash(key);
        int idx = (capacity - 1) & hash;

        Node<K, V> first = storage[idx];

        if (first == null) {
            storage[idx] = new Node<>(hash, key, value, null);
            size++;
            resizeIfNeeded();
            return null;
        }

        if (first instanceof TreeNode) {
            TreeNode<K, V> root = (TreeNode<K, V>) first;
            TreeNode<K, V> found = root.find(root, key);

            if (found != null) {
                V old = found.value;
                found.value = value;
                return old;
            }

            List<TreeNode<K, V>> nodes = new ArrayList<>();
            root.collect(root, nodes);

            nodes.add(new TreeNode<>(hash, key, value, null));
            nodes.sort(Comparator.comparingInt(n -> n.hash));

            storage[idx] = root.build(nodes, 0, nodes.size() - 1);
            size++;
            resizeIfNeeded();
            return null;
        }

        Node<K, V> current = first;

        while (true) {

            if (equalsKey(current, key, hash)) {
                V old = current.value;
                current.value = value;
                return old;
            }

            if (current.next == null) break;

            current = current.next;
        }

        current.next = new Node<>(hash, key, value, null);
        size++;

        int count = 1;
        Node<K, V> temp = first;
        while (temp.next != null) {
            count++;
            temp = temp.next;
        }

        if (count >= TREE_LIMIT && capacity >= MIN_TREE_CAP) {
            treeify(idx);
        }

        resizeIfNeeded();
        return null;
    }

    private void treeify(int idx) {
        Node<K, V> node = storage[idx];
        List<TreeNode<K, V>> list = new ArrayList<>();

        while (node != null) {
            list.add(new TreeNode<>(node.hash, node.key, node.value, null));
            node = node.next;
        }

        list.sort(Comparator.comparingInt(n -> n.hash));

        TreeNode<K, V> root = list.get(list.size() / 2);
        root = root.build(list, 0, list.size() - 1);

        storage[idx] = root;
    }

    public V get(Object key) {
        int hash = hash(key);
        int idx = (capacity - 1) & hash;

        Node<K, V> node = storage[idx];

        if (node instanceof TreeNode) {
            TreeNode<K, V> found = ((TreeNode<K, V>) node).find((TreeNode<K, V>) node, key);
            return found == null ? null : found.value;
        }

        while (node != null) {
            if (equalsKey(node, key, hash)) return node.value;
            node = node.next;
        }

        return null;
    }

    public V remove(Object key) {
        int hash = hash(key);
        int idx = (capacity - 1) & hash;

        Node<K, V> node = storage[idx];

        if (node == null) return null;

        if (node instanceof TreeNode) {
            TreeNode<K, V> root = (TreeNode<K, V>) node;
            TreeNode<K, V> target = root.find(root, key);

            if (target == null) return null;

            TreeNode<K, V> newRoot = root.delete(root, key);

            storage[idx] = newRoot;
            size--;

            return target.value;
        }

        Node<K, V> prev = null;
        Node<K, V> cur = node;

        while (cur != null) {
            if (equalsKey(cur, key, hash)) {
                if (prev == null) {
                    storage[idx] = cur.next;
                } else {
                    prev.next = cur.next;
                }
                size--;
                return cur.value;
            }
            prev = cur;
            cur = cur.next;
        }

        return null;
    }

    private void resizeIfNeeded() {
        if (size < capacity * LOAD_FACTOR) return;

        Node<K, V>[] old = storage;

        capacity *= 2;
        storage = (Node<K, V>[]) new Node[capacity];
        size = 0;

        for (Node<K, V> node : old) {
            if (node == null) continue;

            if (node instanceof TreeNode) {
                List<TreeNode<K, V>> list = new ArrayList<>();
                ((TreeNode<K, V>) node).collect((TreeNode<K, V>) node, list);

                for (TreeNode<K, V> n : list) {
                    put(n.key, n.value);
                }
            } else {
                while (node != null) {
                    put(node.key, node.value);
                    node = node.next;
                }
            }
        }
    }

    static class Node<K, V> {
        final int hash;
        final K key;
        V value;
        Node<K, V> next;

        Node(int hash, K key, V value, Node<K, V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    public static class TreeNode<K, V> extends Node<K, V> {
        TreeNode<K, V> left, right, parent;

        TreeNode(int hash, K key, V value, Node<K, V> next) {
            super(hash, key, value, next);
        }

        TreeNode<K, V> find(TreeNode<K, V> root, Object key) {
            if (root == null) return null;

            if (Objects.equals(root.key, key)) return root;

            TreeNode<K, V> left = find(root.left, key);
            if (left != null) return left;

            return find(root.right, key);
        }

        void collect(TreeNode<K, V> node, List<TreeNode<K, V>> list) {
            if (node == null) return;
            list.add(node);
            collect(node.left, list);
            collect(node.right, list);
        }

        TreeNode<K, V> build(List<TreeNode<K, V>> n, int l, int r) {
            if (l > r) return null;

            int m = (l + r) / 2;
            TreeNode<K, V> root = n.get(m);

            root.left = build(n, l, m - 1);
            root.right = build(n, m + 1, r);

            if (root.left != null) root.left.parent = root;
            if (root.right != null) root.right.parent = root;

            return root;
        }

        TreeNode<K, V> delete(TreeNode<K, V> root, Object key) {
            TreeNode<K, V> target = find(root, key);
            if (target == null) return null;

            List<TreeNode<K, V>> nodes = new ArrayList<>();
            collect(root, nodes);

            nodes.remove(target);

            if (nodes.isEmpty()) return null;

            nodes.sort(Comparator.comparingInt(n -> n.hash));

            return build(nodes, 0, nodes.size() - 1);
        }
    }
}
