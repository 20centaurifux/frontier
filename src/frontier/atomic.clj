(ns frontier.atomic
  "Implements `frontier.core/Frontier` using an atom for atomic updates
  and watches to notify waiting callers."
  (:require [frontier.core :as f]))

(defmacro ^:private require-nat-int-param
  ([x]
   `(require-nat-int-param ~x nil))
  ([x max-value]
   `(let [value# ~x
          limit# ~max-value]
      (when-not (and (integer? value#)
                     (not (neg? value#))
                     (or (nil? limit#) (<= value# limit#)))
        (throw (IllegalArgumentException.
                (str "`" '~x "` must be a non-negative integer"
                     (when limit# (str " <= " limit#)))))))))

(defn- await-threshold [state n timeout-ms timeout-val]
  (let [result (promise)
        key    (Object.)]
    (add-watch state key
               (fn [_ _ _ new-value]
                 (when (>= new-value n)
                   (deliver result new-value))))
    (try
      ;; The frontier may have advanced before the watch was registered.
      (let [value @state]
        (when (>= value n)
          (deliver result value)))
      (deref result timeout-ms timeout-val)
      (finally
        (remove-watch state key)))))

(deftype AtomicFrontier [state]
  f/Frontier
  (current [_]
    @state)

  (advance! [_ n]
    (when-not (and (integer? n) (pos? n))
      (throw (IllegalArgumentException. "n must be a positive integer")))
    (loop []
      (let [value @state]
        (cond
          (>= value n) value
          (compare-and-set! state value n) n
          :else (recur)))))

  (step! [_]
    (swap! state inc'))

  (await! [_ n timeout-ms timeout-val]
    (require-nat-int-param n)
    (require-nat-int-param timeout-ms Long/MAX_VALUE)
    (let [value @state]
      (cond
        (>= value n) value
        (zero? timeout-ms) timeout-val
        :else (await-threshold state n timeout-ms timeout-val)))))

(alter-meta! #'->AtomicFrontier assoc :private true)

(defn atomic-frontier
  "Returns a new thread-safe frontier starting at `initial`, which defaults to `0`."
  ([] (atomic-frontier 0))
  ([initial]
   (require-nat-int-param initial)
   (AtomicFrontier. (atom initial))))