#!/usr/bin/env python3
"""Upload a signed .aab to a Google Play track (default: internal testing).

Used by CI. Needs the service account JSON in PLAY_SERVICE_ACCOUNT_JSON; the account must be
invited in Play Console with "Release apps to testing tracks" for Ironcue.

usage: play_upload.py <bundle.aab> [track] [release name]
"""
import json
import os
import sys

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

PACKAGE = "com.ironcue.app"


def main() -> int:
    aab = sys.argv[1]
    track = sys.argv[2] if len(sys.argv) > 2 else "internal"
    name = (sys.argv[3] if len(sys.argv) > 3 else "")[:50]

    info = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    creds = service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/androidpublisher"]
    )
    edits = build("androidpublisher", "v3", credentials=creds, cache_discovery=False).edits()

    def release(status: str) -> int:
        edit = edits.insert(packageName=PACKAGE, body={}).execute()["id"]
        media = MediaFileUpload(aab, mimetype="application/octet-stream", resumable=True)
        bundle = edits.bundles().upload(packageName=PACKAGE, editId=edit, media_body=media).execute()
        code = bundle["versionCode"]
        body = {"track": track, "releases": [{"name": name or str(code), "versionCodes": [str(code)], "status": status}]}
        edits.tracks().update(packageName=PACKAGE, editId=edit, track=track, body=body).execute()
        edits.commit(packageName=PACKAGE, editId=edit).execute()
        return code

    try:
        code = release("completed")
        print(f"Uploaded version {code} to the {track} track. Testers get it once Play finishes processing.")
    except HttpError as e:
        # An app that has never been published only accepts draft releases.
        if "draft" not in str(e).lower():
            raise
        code = release("draft")
        print(f"Uploaded version {code} to the {track} track as a draft (the app isn't published yet): "
              "open Play Console → Internal testing and press Review release → Start rollout.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
