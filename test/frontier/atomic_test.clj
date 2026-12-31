(ns frontier.atomic-test
  (:require [clojure.test :refer [deftest is use-fixtures]]
            [frontier.atomic :refer [atomic-frontier]]
            [frontier.core :as f]
            [frontier.contract :as ctr]))

(defn- with-atomic-frontier [f]
  (binding [ctr/*frontier* (atomic-frontier)]
    (f)))

(use-fixtures :each with-atomic-frontier)

(deftest starts-at-zero
  (ctr/starts-at-zero))

(deftest advances-monotonically
  (ctr/advances-monotonically))

(deftest only-notifies-watches-on-progress
  (let [state (.-state ^frontier.atomic.AtomicFrontier ctr/*frontier*)
        changes (atom [])]
    (add-watch state ::changes
               (fn [_ _ old new]
                 (swap! changes conj [old new])))
    (try
      (doseq [n [3 3 1 5]]
        (f/advance! ctr/*frontier* n))
      (is (= [[0 3] [3 5]] @changes))
      (finally
        (remove-watch state ::changes)))))

(deftest rejects-invalid-advances
  (ctr/rejects-invalid-advances))

(deftest steps-by-one
  (ctr/steps-by-one))

(deftest returns-observed-value
  (ctr/returns-observed-value))

(deftest returns-timeout-value
  (ctr/returns-timeout-value))

(defn- watch-count []
  (count (.getWatches (.-state ^frontier.atomic.AtomicFrontier ctr/*frontier*))))

(defn- wait-until-registered [expected]
  ;; Only advance once all readers have installed their watches.
  (let [start (System/nanoTime)]
    (loop []
      (cond
        (= expected (watch-count)) true
        (> (- (System/nanoTime) start) 2000000000) false
        :else (do (Thread/sleep 1) (recur))))))

(deftest waits-for-threshold
  (ctr/waits-for-threshold wait-until-registered)
  (is (zero? (watch-count))))

(deftest removes-watch-after-timeout
  (is (= :timeout (f/await! ctr/*frontier* 1 10 :timeout)))
  (is (zero? (watch-count))))

(deftest concurrent-steps
  (ctr/concurrent-steps))

(deftest concurrent-advances
  (ctr/concurrent-advances))

(deftest rejects-invalid-await-arguments
  (ctr/rejects-invalid-await-arguments))

(deftest checks-timeout-bounds
  (ctr/checks-timeout-bounds))

(deftest rejects-invalid-initial-values
  (doseq [initial [-1 1.5]]
    (is (thrown? IllegalArgumentException (atomic-frontier initial)))))

(deftest promotes-to-bigint-on-overflow
  (let [frontier (atomic-frontier Long/MAX_VALUE)
        value (f/step! frontier)]
    (is (instance? clojure.lang.BigInt value))
    (is (= 9223372036854775808N value (f/current frontier)))))

(deftest starts-at-supplied-value
  (let [frontier (atomic-frontier 42)]
    (is (= 42 (f/current frontier)))
    (is (= 43 (f/step! frontier)))))