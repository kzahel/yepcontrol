# First production Play release

Requested by the owner on 2026-10-23. The existing signed **0.7.0 / code 5**
bundle was promoted from Play's library; no new app binary or signing key was needed.
The internal build/signing run is `39844787724`, source
`b87030528328ee517719fadcaaa90c8300f327c4`, AAB SHA-256
`a12bd1369ce92b5c86fdd457f8ec1deaa413dd09dcd3695d2d703e12b923a134`.

Console enables production release creation on this account. No mandatory
closed-test production-access gate was observed. The submitted release selects
all 177 listed countries/regions plus Rest of World (178 targets). Store choices
remain free, Tools, no ads/account, and intended age 13+. Existing listing,
Data safety, privacy, content rating and reviewer pairing instructions accompany
the release. Managed publishing is off; after Google approval, the release can
publish automatically. Submission does not establish public availability.

The existing WIF CI publisher remains limited to internal testing and retains its
app-scoped testing-only permission. First production promotion uses the owner's
Play Console session and the exact already-uploaded bundle. Do not silently
broaden the CI publisher's permissions or switch its default track.

Accessibility declaration: App functionality only, not an accessibility tool;
full prominent disclosure/decline/reopen/agreement/Android-grant demonstration.
The API-specific collection/sharing answer uses the linked Data safety definition:
local-only PIN processing and end-to-end encrypted screen/input content are
outside reportable collection. This does not deny that Accessibility accesses
sensitive screen content, which the native disclosure explicitly describes.
Relay pairing identifiers and optional Firebase delivery identifiers remain
separately declared in Data safety; they do not come from the Accessibility API.

Foreground services: MEDIA_PROJECTION for screen-content streaming, SPECIAL_USE
for an authenticated user-requested remote session with an ongoing Disconnect
notification. The declaration describes immediate interactive response, clean
disconnect/timeout, and interruption of encrypted viewing/input if deferred or
restarted. The updated demo shows normal Android projection consent, actual
decoded video and the visible session/Disconnect notification.

Nonblocking Console warnings for code 5 concern missing deobfuscation/native
symbol uploads; no target-SDK, ABI, signature or 16-KiB blocker was reported.

Sources checked 2026-10-23:

- https://support.google.com/googleplay/android-developer/answer/9859348
- https://support.google.com/googleplay/android-developer/answer/10964491
- https://support.google.com/googleplay/android-developer/answer/13392821
- https://support.google.com/googleplay/android-developer/answer/10787469

## Submission — 2026-10-23

The owner authorized public Play publication. At **05:27 UTC**, Console accepted
**Send changes for review** for the eleven pending changes and displayed
**Changes in review**, including production **0.7.0 / Start full rollout**.
Automated quick checks were still running; Console says the changes are sent to
review when those checks succeed. There was no remaining advertising-ID blocker:
the saved answer is **No**, consistent with the app's permissions and SDKs.

**This is a submission, not Google approval or public store availability.**
Managed publishing is off, so approved changes are set to publish automatically.
Check Publishing overview and the public listing before announcing availability.
No app binary, signing key, CI release permissions or default publication track
changed for this promotion. Play-installed physical acceptance and natural
unplugged overnight/reboot qualification remain separate.

## Reviewer demonstration

Both Accessibility and foreground-service declarations link the
[140-second demonstration](https://github.com/kzahel/yepcontrol/releases/download/play-review-v0.7.0/yepcontrol-play-review.mp4).
It was recorded on an owned Android 15 emulator and an isolated browser against
the hosted relay. The debug app's functional source matches the signed candidate;
this recording does not establish Play-installed physical acceptance.

The recording shows disclosure decline and agreement, normal Android accessibility
grant, paired browser viewing and navigation, normal screen-sharing consent,
actual smooth video (42 decoded frames), the ongoing Disconnect notification,
and disconnect. Its fixture was revoked and the emulator/browser reaped. The
public anonymous download matches SHA-256
`b9be0ae736a87f1a82bf34cf1a019e8f797405b6338a6f30d3f50d2ef5ea7029`;
full H.264 decode passed. The media-only prerelease is not an app distribution.

Android 15 hides notification content during screen sharing. The demonstration
therefore stops smooth sharing before showing the readable session notification;
it does not disable Android's protection. See
[Android's screen-sharing protections](https://developer.android.com/about/versions/15/behavior-changes-all#screen-share-protections).

## Follow-up

After review, verify the production release is available in Console and the public
listing opens without tester enrollment. Preserve any policy feedback and address
it before submitting another candidate. Run a Play-installed acceptance check within existing
device authorization; emulator/debug evidence does not substitute for that check.

## Public availability — 2026-10-25

The owner reported Google approval. An anonymous HTTPS fetch of the
[public listing](https://play.google.com/store/apps/details?id=com.yepcontrol.app&hl=en&gl=US)
confirms **YepControl – Remote Phone**, developer **Graehl Arts**, **Install**,
Tools, Everyone / Users Interact, and the first-public-release notes. The store
shows an update date of Oct 23, 2026. No tester enrollment or Google sign-in is
needed to view the listing. This establishes public availability; the exact
review-completion time was not inspected in Console. The promoted candidate
remains the existing signed 0.7.0/code-5 bundle above. Play-installed physical
acceptance and natural overnight qualification remain separate.

## Play-installed smoke check — 2026-10-25

The attached Pixel 7a now passes basic computer-browser viewing/navigation,
background wake/reconnect and consented smooth video using Play-installed
**0.7.0/code 5**, with the expected Play signer and installer. This account is
enrolled in internal testing, so this checks the same promoted binary through
Play rather than independently proving production-track delivery. The run also
reproduces an avoidable roughly 30-second check-to-control wait. See the
[timings, cause and qualification limits](../connection-delay.md). This does
not replace natural overnight, physical credential/reboot or broader acceptance.

## Android 0.8.0 production preparation — 2026-10-25

The owner authorized autonomous production deployment and publication after
physical acceptance. The source, signed AAB hash and internal publication
receipts are in [the 0.8.0 beta record](android-beta.md#android-080--code-6--2026-10-25).
The attached Pixel 7a received **0.8.0/code 6 through Google Play** as an in-place
update and passed [prepared-session and control acceptance](../connection-delay.md#production-and-play-installed-acceptance--2026-10-25)
against the new production relay. Pairing and native grants survived the update.

The exact internal code-6 bundle was promoted into a production release draft,
with **100% rollout / all targeted countries**, the connection-improvement notes
and no supported-device losses. Console reported only the existing nonblocking
missing deobfuscation/native-symbol warnings. The rollout was saved to Publishing
overview; managed publishing remains off. Automated quick checks completed and
Console displayed **Your changes can now be sent for review**.

At **18:54 UTC**, the final **Send changes for review** confirmation repeatedly
closed without an error or a submission receipt. A fresh tab and native browser
input did not change the persisted result: **Changes not yet submitted for
review / Production / 0.8.0 / Start full rollout**. Submission activity still
contained only the earlier published 0.7.0 submission. The owner was asked to
try the ready final control; the tested release remains saved.
**Production submission, Google approval and public availability of 0.8.0 are
not yet established.** Internal 0.8.0 and the production website/relay are live.

No signing keys, service-account permissions, Console declarations, store
listing or CI publication track were changed for this promotion. Private
screenshots and release receipts remain in ignored `.local/prepared-release/`.

### Later availability confirmation — 2026-10-26

Console Submission activity now records **Submission 2 / Production / 0.8.0 /
Published**, submitted **Oct 25 at 22:33 local** and published at **22:44 local**.
Its recorded source is **API**. This supersedes the earlier unsubmitted status
above. That submission minute matches the later code-7 internal publication;
the internal publisher used an app-wide commit with review submission enabled,
which can include production changes already staged in Console. The code-6
public rollout had already been authorized and physically accepted. Code 7
itself was not the production artifact in that submission.

The internal publisher now explicitly requests `changesNotSentForReview=true`
and retains `changesInReviewBehavior=ERROR_IF_IN_REVIEW`, without a fallback to
review submission. It still writes only the internal track and reports
`internal_committed` / `reviewRequested: false`. Thirteen publishing regressions
pass, including a pending-production-track fixture. This change has not been
used for a live new internal release yet; a server refusal must fail closed.
It is not used as a workaround for submitting the prepared production rollout.
See [Google's app-edit commit contract](https://developers.google.com/android-publisher/api-ref/rest/v3/edits/commit).

## Android 0.8.3 production preparation — 2026-10-26

The exact signed **0.8.3/code-9** internal candidate has passed Play-installed
Pixel 7a acceptance, including preserved pairing/permissions, browser control,
an independently observed remote Home action and real scanner Back/Close/retry.
Its signing and internal-delivery provenance are in
[the beta receipt](android-beta.md#android-083--code-9--2026-10-26).
The temporary test pairing is revoked, its browser refuses access and has
exited, and media projection is null.

Console promoted that already-uploaded code-9 bundle to a production draft,
with the now-published code-6 release as its predecessor. The saved release selects
**100% rollout / all targeted countries**, has no supported-device losses and
shows only the existing missing deobfuscation/native-symbol warnings. Its notes
cover clearer two-device setup, QR/link pairing, scanner feedback and faster
reconnects. Listing, declarations, signing identity and CI publication permissions
remain unchanged; the CI publisher is still internal-only.

Console confirmed **Your change has been saved** and directed the owner to
Publishing overview for the separate final review submission. Saving does not
establish submission, approval or public availability of 0.8.3.

### Final review submission remains unconfirmed

Quick checks completed and Console displayed **Your changes can now be sent for
review**. The final **Send changes for review** confirmation closed without an
error or a submission receipt using the semantic control, a screenshot-based
click and the focused keyboard control. A fresh page still showed **Changes
not yet submitted for review / Production / 0.8.3 / Start full rollout**.
Submission activity showed only the published 0.7.0 and 0.8.0 submissions.
No sign-in challenge was open. The tested code-9 rollout remains saved and ready
in the owner's Publishing overview; its final control needs an owner UI attempt.
This is an observed Console submission blocker, not a request for new publication
authorization. No API commit is used to submit it indirectly.

## Android 0.9.0 production preparation — 2026-10-26

The owner authorized autonomous phone-first pairing implementation, end-to-end
verification, website deployment and Play publication. Android **0.9.0/code 10**
passes [release and Play-installed physical acceptance](android-beta.md#android-090--code-10--2026-10-26),
including preserved access, real browser control and protected QR creation. The
matching [website/relay](../phone-first-pairing.md#production-website-and-relay--2026-10-26)
is live. The exact accepted internal bundle was promoted in Console into a new
production release, replacing the earlier unsent 0.8.3 candidate.

The saved release selects **100% rollout / all existing targeted countries**,
has no supported-device losses and only the existing deobfuscation/native-symbol
warnings. Notes describe phone-issued QR pairing, retained browser-first pairing,
clearer setup/scanner feedback and faster reconnects. Listing, declarations,
signing identity, account permissions and CI publication scope are unchanged.
Managed publishing remains off.

Console confirmed the change was saved and quick checks completed. The final
**Send changes for review** confirmation repeatedly closed without an error or
submission receipt through semantic, native accessibility and focused native
keyboard controls, including a foreground window and fresh page load. The
persisted result remains **Changes not yet submitted for review / Production /
0.9.0 / Start full rollout**. Submission activity still contains only the earlier
published 0.7.0 and 0.8.0 submissions. Browser error logs contain no reported error;
no sign-in challenge is open.

The tested rollout is saved and ready in the owner's Publishing overview; the
final confirmation needs an owner UI attempt. This is a Console submission
blocker, not a request for new publication authorization. No API commit requests
production review indirectly. **Production submission, Google approval and public
availability of 0.9.0 are not established.** Internal Play 0.9.0 and the production
website/relay are live. Private Console receipts remain in
`.local/phone-first-release/`.

### Production review submitted — 2026-10-27

After the owner's renewed publication instruction, the final Console
confirmation succeeded. Publishing overview now displays **Changes in review**,
**Your changes are now in review**, and **Production / 0.9.0 / Start full rollout**.
This supersedes the unconfirmed submission status recorded above.

The accepted **0.9.0/code-10** bundle is submitted for **100% production rollout**
across the existing targeted countries. Managed publishing remains **off**, so
the rollout can publish automatically after Google approval. Submission is
confirmed; Google approval and public availability of 0.9.0 remain pending.
The website/relay is already live. The private Console screenshot is
`.local/phone-first-release/production-submitted-20261027.jpg`.

## Android 0.10.0 / code 11 — full rollout submitted, 2026-10-31

The owner's explicit autonomous release request authorizes 100% Android and
website publication after validation. Android **0.10.0/code 11** passes
[signed CI qualification and an in-place internal Play update on the paired
physical phone](android-beta.md#android-0100--code-11--2026-10-31), including retained
browser authority, real CLI adoption/control/configuration capture, independent
removal, live configuration video and restored protected-mode behavior.

That exact accepted internal bundle is promoted in Console to production,
with **100% rollout / all existing targeted countries**. No supported devices
are lost; only the existing deobfuscation/native-symbol warnings remain.
Release notes explain terminal control, the unrestricted-control setting and
its one-time enablement for existing paired installations. Listing, declarations,
signing identity and CI's internal-only publication scope are unchanged.

Console confirms **1 change sent for review**, **Changes in review**, and
**Production / 0.10.0 / Start full rollout**. Managed publishing remains **off**.
Quick checks have finished and Console adds **Your changes are now in review**.
Google approval and actual public availability of 0.10.0 are not yet established.
The rollout can publish automatically after approval without another
managed-publishing hold.

The [website/relay 0.4.0 release](../relay-releases.md) is already live with public
admission. Existing public 0.9.0 hosts remain compatible. Private submission and
installed-build receipts remain in ignored `.local/unrestricted-proof/`.

## Android 0.10.0 / code 11 — public availability confirmed, 2026-10-31

A fresh authenticated Console check confirms approval and publication:
Publishing overview says **Last published on October 31, 2026**, and the
production release details show **Available on Google Play**, **11 (0.10.0)**,
**100%** rollout and **Available in 178 of 178 countries / regions**. Console
records **Released on Oct 31 2:41 AM** in its displayed time zone. This supersedes
the pending-review status above.

A separate signed-out HTTP fetch of the [public Google Play listing](https://play.google.com/store/apps/details?id=com.yepcontrol.app&hl=en&gl=US)
confirms version **0.10.0**, updated October 31 and the terminal/unrestricted-control
release notes. The production update is publicly available; delivery to each
individual device can still take longer. No rollout changes were needed.
Private Console snapshots and the public response remain in ignored
`.local/unrestricted-proof/`.

## Android 0.11.1 / code 13 — full rollout review requested, 2026-11-01

The owner's autonomous camera/microphone release request authorizes production
promotion after all six independent Sol 6.1 High phase reviews and internal
Play-installed physical acceptance. The final reviewer approves exactly
**0.11.1/code 13** from source `81b85fe7b20bc6d2c04c9dbf735e4482791ac391`, signed
by [release run 41267812486](https://github.com/kzahel/yepcontrol/actions/runs/41267812486),
with no blocking findings or remaining required pre-promotion validation. Its
[signed/internal and physical acceptance record](android-beta.md) includes
preserved pairing/settings, screenshot-service regression recovery, actual
direct/relay camera/audio, securely locked capture, one guarded restoration,
real CLI operations and cleanup. Internal code 12 failed physical acceptance
and is excluded from production.

The exact accepted internal artifact is promoted through Console, without a
rebuild or another upload. Signed AAB SHA-256:
`f16a3c11165d87ee0b11a0e11c5a48a33023283d217e1e3183c9d888c116921c`.
The production preview contains only **13 (0.11.1)**, replaces public code 11,
and specifies **100.0% / all existing targeted countries** (178 regions).
No supported devices are lost. Only the same deobfuscation/native-symbol
warnings remain. CI's publisher stays internal-only; no account permissions,
review guard, signing identity or country selection are expanded.

Console accepts the final **Send 2 changes for review** confirmation and shows
**Changes in review**, **Production / 0.11.1 / Start full rollout**, and the
English full-description update. Reviewer access instructions and the separate
camera/microphone foreground-service declarations are included under **What
you've told us**. Their demonstration remains the explicitly identified
synthetic emulator/debug movie, separate from installed physical acceptance.

Initially Console displays **Running quick checks for commonly found issues**,
with forwarding to review conditional on their successful completion. A later
fresh check confirms **Your changes are now in review** and no remaining quick
check meter. Initial checks have completed; Google approval and public
availability remain pending. Managed publishing remains **off**, allowing
publication automatically after approval. Public 0.10.0/code 11 remains the last
confirmed public release.

The [website/relay 0.5.0 release](../relay-releases.md) is already live and remains
compatible with released hosts. Optional sensors require their separate phone
settings and Android permissions; both settings default off on first setup and
upgrades from hosts without them, while later updates preserve explicit choices.
Private Console submission and installed-build receipts remain ignored under
`.local/media-access/implementation/phase-6/`.

## Android 0.12.0 / code 14 — accepted full-rollout preparation, 2026-11-02

The owner authorized optional advanced control, in-place internal Play-installed
Moto acceptance and promotion of the accepted artifact to 100% production. The
[installed acceptance](android-beta.md#in-place-moto-acceptance--2026-11-02)
passes preserved signing/pairings/settings, phone-only setup, ordinary remote
Start from an absent helper/disabled listener, advanced taps/hold/swipe and Maps
settings navigation, protected setup, Stop and ordinary fallback. The current
network is already trusted: fresh Android approval and physical reboot are not
newly qualified. The temporary controller is revoked and the phone is cleaned up.

The exact signed internal artifact from app source
`b7473f0e946f6a9d858f6872d824c8f2fc495789`, [release run 41354475580](https://github.com/kzahel/yepcontrol/actions/runs/41354475580),
is promoted through Console, without rebuilding or uploading. AAB SHA-256:
`39f449794070cb336bbb31d2fa3d9941ae32f090582d7dfc3814882fb305d65f`.
The saved production release contains only **14 (0.12.0)**, selects **100.0% /
all existing targeted countries**, and loses no supported devices. The previous
code-13 review is withdrawn to supersede it. Console's two nonblocking warnings
are increased download size and absent deobfuscation mapping; native symbols are
attached. Managed publishing remains off.

The English description now explains the optional phone-only setup, Wi-Fi /
Developer options / Wireless debugging requirements, explicit Start/Stop and
possible on-phone approval. Reviewer instructions add advanced setup within
their 500-character limit. The existing foreground-service declaration links
the [0.12.0 demonstration](https://github.com/kzahel/yepcontrol/releases/tag/play-review-v0.12.0),
whose advanced segment is an explicitly identified owned-emulator recording.

Quick checks complete without a blocking issue. The final Console confirmation
repeatedly closes without a submission receipt through semantic, keyboard and
visual controls, including a fresh tab; persisted state remains **Changes not
yet submitted for review**. No browser error or sign-in challenge is reported.

A temporary, explicit code-14-only reconciliation requests review using the
existing CI identity, without broadening its account permissions. It verifies
the accepted source/run/hash, completed internal and production 14, all 178
regions and the exact saved English description. It writes no bundle or track,
revalidates unchanged state, commits only once, and retains
`ERROR_IF_IN_REVIEW` so it cannot cancel another review. Boundary regressions
cover another production version, other tracks, reduced rollout/countries,
changed copy, concurrent changes and unknown commit outcome. The normal beta
publisher's internal-only behavior remains unchanged. Remove the temporary
entry point immediately after reconciling the result.

The first reconciliation checks stop before commit because the API represents
Console's 178 regions as **177 explicit countries plus Rest of world**, rather
than 178 country objects. The guard now requires that exact representation and
still refuses a lost country or disabled Rest of world. No rollout or country
write is performed by those checks.

This records a prepared rollout and reconciliation intent, not review acceptance,
Google approval or public availability. The outcome will be recorded separately.
Google documents [app-wide edit commit behavior](https://developers.google.com/android-publisher/api-ref/rest/v3/edits/commit)
and the distinction between [pre-review checks and review](https://support.google.com/googleplay/android-developer/answer/14807773?hl=en).

### Full-rollout review accepted — 2026-11-02

The bounded [review reconciliation run 41398877520](https://github.com/kzahel/yepcontrol/actions/runs/41398877520)
succeeds at **06:16 UTC**, retaining the exact signed code-14 checksum, 100%
rollout and 178 regions. Its receipt reports `accepted_code14_review_requested`.
A fresh Console load independently confirms **Changes in review**, **Your
changes are now in review**, and **Production / 0.12.0 / Start full rollout**,
alongside the saved English listing and updated reviewer/declaration information.
Pre-review checks are complete. The temporary review entry point, workflow input
and its release-specific tests are removed immediately after verification;
the ordinary publisher retains its internal-only/review-deferral behavior and
review-cancellation guard. No signing or account permissions change.

The accepted **0.12.0/code-14 artifact is submitted for 100% production rollout**.
Managed publishing is **off**, so it can publish automatically after Google
approval. **Google approval and actual public availability are still pending**;
0.10.0/code 11 remains the last confirmed public version. Internal Play 0.12.0
and the compatible production website/relay are available. Private submission,
installed-update and cleanup receipts remain under `.local/advanced-control/`.

## Android 0.14.0 / code 17 — full rollout submitted, internal track paused, 2026-12-13

The owner authorized folding optional developer TCP ADB (`:5555`) arm/disarm,
Quick Settings tile, armed status notification, post-unlock Wi-Fi auto-arm after
restart, and single-RPC CLI control directly into `com.yepcontrol.app` (zero new
manifest permissions, explicit local-only opt-ins), pausing the internal testing
track, and submitting `0.14.0/code 17` directly for **100% production rollout**.

Exact source `559c9ee3092b53a901e1a19b84d430c2dd07b2aa` passes full
[Checks 49115468600](https://github.com/kzahel/yepcontrol/actions/runs/49115468600)
and the full [Android release artifacts 49115471544](https://github.com/kzahel/yepcontrol/actions/runs/49115471544)
gate (including `emulator-smoke / device`, `hosted-pairing`, `hosted-control`,
`:app:lintRelease`, `:app:bundleRelease`, manifest verification, and upload
signing). Downloaded `yepcontrol-play-17` receipt and SHA-256 verified before
upload: `f487a52a8a219b37564b9f849ce48241b0be634f8d855eb048c150ee5b3c2b77`
(35,744,397 bytes).

In Play Console:
- **Internal testing track:** paused (**This track is paused / Inactive**; testers
  no longer receive internal releases).
- **Production release:** uploaded exact signed `17 (0.14.0)` replacing
  `16 (0.13.1)`, **100.0% rollout / all targeted countries**, **0 supported
  devices lost** (7,442 Phone, 5,086 Tablet, 2,615 TV, 29 Car, 42 Desktop,
  2 Android XR), and only the existing nonblocking deobfuscation-mapping warning.
- **Publishing overview:** confirmed **Changes in review** for
  **Production / 17 (0.14.0) / Start full rollout** with **Managed publishing off**
  (automated quick checks running; changes are queued to enter Google review once
  quick checks complete and publish automatically on approval).

**This records Play Console submission, not Google approval or public store
availability.** Signed artifact and build receipt remain ignored under
`.local/release-0.14.0/`.
