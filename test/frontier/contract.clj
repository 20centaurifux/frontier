(ns frontier.contract
  (:require [clojure.test :refer [is]]
            [frontier.core :as f]))

(def ^:dynamic *frontier*
  "A fresh frontier starting at zero, bound by the implementation's fixture.")

(defn starts-at-zero []
  (is (= 0 (f/current *frontier*))))

(defn advances-monotonically []
  (is (= 3 (f/advance! *frontier* 3)))
  (is (= 3 (f/advance! *frontier* 3)))
  (is (= 3 (f/advance! *frontier* 1)))
  (is (= 3 (f/current *frontier*))))

(defn rejects-nonpositive-advances []
  (doseq [n [-1 0]]
    (is (thrown? IllegalArgumentException (f/advance! *frontier* n))))
  (is (= 0 (f/current *frontier*))))

(defn steps-by-one []
  (f/advance! *frontier* 3)
  (is (= 4 (f/step! *frontier*)))
  (is (= 4 (f/current *frontier*))))

(defn returns-observed-value []
  (is (= 0 (f/await! *frontier* 0 0 :timeout)))
  (f/advance! *frontier* 5)
  (is (= 5 (f/await! *frontier* 3 0 :timeout))))

(defn returns-timeout-value []
  (is (= :pending (f/await! *frontier* 1 0 :pending)))
  (is (nil? (f/await! *frontier* 1 10 nil))))

(defn waits-for-threshold []
  (let [result (future (f/await! *frontier* 2 2000 :timeout))]
    (f/step! *frontier*)
    (is (= :pending (deref result 50 :pending)))
    (f/advance! *frontier* 3)
    (is (= 3 (deref result 2500 :timeout)))))

(defn rejects-negative-await-arguments []
  (is (thrown? IllegalArgumentException (f/await! *frontier* -1 0 :timeout)))
  (is (thrown? IllegalArgumentException (f/await! *frontier* 0 -1 :timeout))))