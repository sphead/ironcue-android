"""
Train RepWise's on-device starting-weight model.

Data: OpenPowerlifting (https://www.openpowerlifting.org) bulk CSV, public domain.
      Download openpowerlifting-latest.zip from https://openpowerlifting.gitlab.io/opl-csv/bulk-csv.html

Model: inputs  [is_male (0/1), age (years), bodyweight (kg), experience (0 first meet, 1 = 2-4 meets, 2 = 5+)]
       outputs [squat, bench, deadlift] one-rep max in kg.
       A small MLP trained with a pinball (quantile) loss at q=0.30 on log(kg), so a prediction is the
       weight ~70% of comparable lifters can beat. That keeps starting weights on the light side.
       The app then scales competition-lifter numbers down for gym-goers (StartingWeights.populationScale).

Usage:
    pip install tensorflow-cpu pandas
    python ml/train_starting_weight.py openpowerlifting-latest.zip \
        --out app/src/main/assets/starting_weight.tflite
"""
import argparse
import datetime as dt
import json
import zipfile

import numpy as np
import pandas as pd
import tensorflow as tf

COLS = ["Name", "Sex", "Event", "Equipment", "Age", "BodyweightKg",
        "Best3SquatKg", "Best3BenchKg", "Best3DeadliftKg", "Date"]
QUANTILE = 0.30
SEED = 7


def load(path: str) -> pd.DataFrame:
    if path.endswith(".zip"):
        z = zipfile.ZipFile(path)
        name = next(n for n in z.namelist() if n.endswith(".csv"))
        f = z.open(name)
    else:
        f = open(path, "rb")
    return pd.read_csv(f, usecols=COLS, dtype={"Name": str, "Sex": str, "Event": str,
                                               "Equipment": str, "Date": str}, low_memory=False)


def prepare(df: pd.DataFrame, max_rows: int):
    df = df[(df.Event == "SBD") & (df.Equipment == "Raw") & df.Sex.isin(["M", "F"])]
    df = df.dropna(subset=["Age", "BodyweightKg", "Best3SquatKg", "Best3BenchKg", "Best3DeadliftKg"])
    df = df[(df.Best3SquatKg > 0) & (df.Best3BenchKg > 0) & (df.Best3DeadliftKg > 0)]
    df = df[(df.Age >= 16) & (df.Age <= 75) & (df.BodyweightKg >= 40) & (df.BodyweightKg <= 180)]
    df = df.sort_values("Date")
    df["meet_n"] = df.groupby(["Name", "Sex"]).cumcount()
    df["exp"] = np.select([df.meet_n == 0, df.meet_n <= 3], [0, 1], 2)
    if len(df) > max_rows:
        df = df.sample(max_rows, random_state=SEED)
    x = np.stack([(df.Sex == "M").astype("float32"), df.Age.astype("float32"),
                  df.BodyweightKg.astype("float32"), df.exp.astype("float32")], axis=1)
    y = np.log(df[["Best3SquatKg", "Best3BenchKg", "Best3DeadliftKg"]].to_numpy("float32"))
    return x, y


def pinball(q):
    def loss(y_true, y_pred):
        e = y_true - y_pred
        return tf.reduce_mean(tf.maximum(q * e, (q - 1) * e))
    return loss


def build(x_train):
    norm = tf.keras.layers.Normalization(axis=-1)
    norm.adapt(x_train)
    inp = tf.keras.Input(shape=(4,), name="features")
    h = norm(inp)
    h = tf.keras.layers.Dense(32, activation="relu")(h)
    h = tf.keras.layers.Dense(32, activation="relu")(h)
    log_kg = tf.keras.layers.Dense(3, name="log_kg")(h)
    train_model = tf.keras.Model(inp, log_kg)
    kg = tf.keras.layers.Lambda(tf.exp, name="kg")(log_kg)
    export_model = tf.keras.Model(inp, kg)
    return train_model, export_model


def export_weights(train_model) -> dict:
    """Portable weights (plain JSON) so any platform can run the model with a few lines of math:
    h = (x - mean) / std; h = relu(h @ W1 + b1); h = relu(h @ W2 + b2); kg = exp(h @ W3 + b3)."""
    norm = next(l for l in train_model.layers if isinstance(l, tf.keras.layers.Normalization))
    dense = [l for l in train_model.layers if isinstance(l, tf.keras.layers.Dense)]
    out = {
        "mean": np.asarray(norm.mean).reshape(4).tolist(),
        "std": np.sqrt(np.maximum(np.asarray(norm.variance).reshape(4), 1e-12)).tolist(),
    }
    for i, d in enumerate(dense, start=1):
        w, b = d.get_weights()
        out[f"W{i}"] = w.tolist()  # shape [in, out]
        out[f"b{i}"] = b.tolist()
    return out


def export_tflite(train_model) -> bytes:
    """Bakes the trained weights in as constants (no variables) → a tiny, frozen [1,4] → [1,3] kg model."""
    norm = next(l for l in train_model.layers if isinstance(l, tf.keras.layers.Normalization))
    dense = [l for l in train_model.layers if isinstance(l, tf.keras.layers.Dense)]
    mean = tf.constant(np.asarray(norm.mean).reshape(1, 4), tf.float32)
    std = tf.constant(np.sqrt(np.maximum(np.asarray(norm.variance).reshape(1, 4), 1e-12)), tf.float32)
    weights = [(tf.constant(d.get_weights()[0]), tf.constant(d.get_weights()[1])) for d in dense]

    @tf.function(input_signature=[tf.TensorSpec([1, 4], tf.float32, name="features")])
    def serve(features):
        h = (features - mean) / std
        for i, (w, b) in enumerate(weights):
            h = tf.matmul(h, w) + b
            if i < len(weights) - 1:
                h = tf.nn.relu(h)
        return {"kg": tf.exp(h)}

    conv = tf.lite.TFLiteConverter.from_concrete_functions([serve.get_concrete_function()])
    return conv.convert()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("data")
    ap.add_argument("--out", default="starting_weight.tflite")
    ap.add_argument("--max-rows", type=int, default=800_000)
    ap.add_argument("--epochs", type=int, default=8)
    a = ap.parse_args()

    tf.keras.utils.set_random_seed(SEED)
    x, y = prepare(load(a.data), a.max_rows)
    print(f"rows after filtering: {len(x):,}")
    idx = np.random.default_rng(SEED).permutation(len(x))
    cut = int(len(x) * 0.9)
    tr, te = idx[:cut], idx[cut:]

    train_model, export_model = build(x[tr])
    train_model.compile(optimizer=tf.keras.optimizers.Adam(3e-3), loss=pinball(QUANTILE))
    train_model.fit(x[tr], y[tr], validation_data=(x[te], y[te]),
                    epochs=a.epochs, batch_size=1024, verbose=2)

    pred = np.exp(train_model.predict(x[te], batch_size=4096, verbose=0))
    actual = np.exp(y[te])
    lifts = ["squat", "bench", "deadlift"]
    metrics = {}
    for i, name in enumerate(lifts):
        metrics[name] = {
            "share_lifting_more_than_prediction": float((actual[:, i] >= pred[:, i]).mean()),
            "median_abs_error_kg": float(np.median(np.abs(actual[:, i] - pred[:, i]))),
        }
    print(json.dumps(metrics, indent=2))

    # Sanity examples
    examples = np.array([[1, 25, 80, 0], [1, 35, 90, 2], [0, 28, 62, 0], [0, 45, 70, 1]], dtype="float32")
    for e, p in zip(examples, export_model.predict(examples, verbose=0)):
        print(f"male={int(e[0])} age={int(e[1])} bw={int(e[2])} exp={int(e[3])} → "
              f"squat {p[0]:.0f} · bench {p[1]:.0f} · deadlift {p[2]:.0f} kg")

    tflite = export_tflite(train_model)
    with open(a.out, "wb") as f:
        f.write(tflite)
    meta = {
        "inputs": ["is_male", "age_years", "bodyweight_kg", "experience_0_1_2"],
        "outputs_kg": lifts,
        "quantile": QUANTILE,
        "rows": int(len(x)),
        "source": "OpenPowerlifting (openpowerlifting.org), raw SBD meets",
        "trained": dt.date.today().isoformat(),
        "metrics_holdout": metrics,
    }
    with open(a.out.replace(".tflite", ".json"), "w") as f:
        json.dump(meta, f, indent=2)
    weights = export_weights(train_model)
    with open(a.out.replace(".tflite", "_weights.json"), "w") as f:
        json.dump(weights, f)
    # Self-check: plain math must match the TFLite model.
    interp = tf.lite.Interpreter(model_content=tflite)
    interp.allocate_tensors()
    for e in examples:
        interp.set_tensor(interp.get_input_details()[0]["index"], e.reshape(1, 4))
        interp.invoke()
        tfl = interp.get_tensor(interp.get_output_details()[0]["index"])[0]
        h = (e - np.array(weights["mean"])) / np.array(weights["std"])
        h = np.maximum(h @ np.array(weights["W1"]) + np.array(weights["b1"]), 0)
        h = np.maximum(h @ np.array(weights["W2"]) + np.array(weights["b2"]), 0)
        plain = np.exp(h @ np.array(weights["W3"]) + np.array(weights["b3"]))
        assert np.allclose(plain, tfl, rtol=1e-3), (plain, tfl)
    print("plain-math export matches TFLite")
    print(f"wrote {a.out} ({len(tflite) / 1024:.1f} KB)")


if __name__ == "__main__":
    main()
