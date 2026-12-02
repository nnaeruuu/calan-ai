import os, json, time, requests

CACHE = os.path.expanduser("~/.cache/groq_models.json")
TTL = 3600
FALLBACK = ["llama-3.3-70b-versatile", "llama-3.1-8b-instant"]
SKIP = ("whisper", "orpheus", "guard", "safeguard", "tts")

def get_models():
    try:
        if time.time() - os.path.getmtime(CACHE) < TTL:
            return json.load(open(CACHE))
    except OSError:
        pass
    try:
        r = requests.get(
            "https://api.groq.com/openai/v1/models",
            headers={"Authorization": f"Bearer {os.environ['GROQ_API_KEY']}"},
            timeout=10,
        )
        r.raise_for_status()
        models = sorted(
            m["id"] for m in r.json()["data"]
            if m.get("active", True) and not any(s in m["id"] for s in SKIP)
        )
        os.makedirs(os.path.dirname(CACHE), exist_ok=True)
        json.dump(models, open(CACHE, "w"))
        return models
    except Exception:
        return FALLBACK

def pick_model():
    models = get_models()
    for i, m in enumerate(models, 1):
        print(f"{i}. {m}")
    return models[int(input("Pilih nomor: ")) - 1]

if __name__ == "__main__":
    print("Dipilih:", pick_model())
