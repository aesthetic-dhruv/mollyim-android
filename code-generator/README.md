# The Code Generator

Separate admin app for Raj/Angel only. It connects to the BaatCheet server
(https://baatcheetserver.pythonanywhere.com), asks for Raj's permanent
6-digit secret password (verified on the server, never stored in this app or
in code), and generates one-time skip codes to share:

- Phone-skip code: `ABC123DE` format (capital letters, digits, capital letters)
- Email-skip code: `1234AB` format (digits, then capital letters)

Codes expire (default 7 days), work only once, and a fresh code is needed
for every later login or reinstall. Wrong password/code attempts are
rate-limited on the server. Optional bound email/handle restricts a code
to one account.

Build: `./gradlew :code-generator:assembleDebug`
The nightly workflow publishes `The-Code-Generator.apk` in the nightly release.
