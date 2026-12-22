"""Copies the Terms and Privacy Policy (English, French, Spanish) from the website repo into legal.json.
The website is the only source, so the apps and ironcue.app can't say different things.
Usage: python3 shared/i18n/legal_sync.py ../iron_core_website   (then run build.py)"""
import json, os, re, sys

web = os.path.abspath(sys.argv[1])
sys.path.insert(0, web)
from legal_pages import app_docs  # noqa: E402

version = re.search(r'policy_version="([\d-]+)"', open(os.path.join(web, "build.py"), encoding="utf-8").read())[1]
out = {"version": version, "docs": app_docs("support@ironcue.app", version)}
here = os.path.dirname(os.path.abspath(__file__))
json.dump(out, open(os.path.join(here, "legal.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print("legal.json", version)
