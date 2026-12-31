(ns frontier.atomic
  "Implements `frontier.core/Frontier` using an atom for atomic updates
  and watches to notify waiting callers."
  (:require [frontier.core :as f]))

(defmacro ^:private require-nat-int-param
  [x]
  `(when-not (and (integer? ~x)
                  (>= ~x 0))
     (throw (IllegalArgumentException. (str '~x " must be ")))))

(deftype AtomicFrontier [state]
  f/Frontier
  (current [_]
    @state)

  (advance! [_ n]
    (when-not (and (number? n) (pos? n))
      (throw (IllegalArgumentException. "n must be > 0")))
    (swap! state max n))

  (step! [_]
    (swap! state inc))

  (await! [_ n timeout-ms timeout-val]
    (require-nat-int-param n)
    (require-nat-int-param timeout-ms)
    (let [result (promise)
          key    (Object.)]
      (add-watch state key
                 (fn [_ _ _ new-value]
                   (when (>= new-value n)
                     (deliver result new-value))))
      (try
        (let [current-value @state]
          (when (>= current-value n)
            (deliver result current-value)))

        (deref result timeout-ms timeout-val)

        (finally
          (remove-watch state key))))))

(alter-meta! #'->AtomicFrontier assoc :private true)

(defn atomic-frontier
  "Returns a new thread-safe frontier starting at `initial`, which defaults to `0`."
  ([] (atomic-frontier 0))
  ([initial]
   (require-nat-int-param initial)
   (AtomicFrontier. (atom initial))))