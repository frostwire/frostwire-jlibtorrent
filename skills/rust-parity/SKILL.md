---
name: rust-parity
description: Review Rust parity with jlibtorrent when changing bindings, protocol contracts or shared test vectors.
---

# Rust parity with jlibtorrent

Use frostwire-rlibtorrent/docs/PARITY.md to locate the matching safe Rust API and test. Record the jlibtorrent branch, libtorrent revision and native build flags. Compare RC_2_1 against RC_2_1. Keep RC_2_0 behavior separate. Exercise empty values, binary strings, exceptions, alert lifetime after a pop and session teardown. Compare semantic values and errors across languages. Never compare pointer values or assume equal object layout.

## Evidence for a change

Run both implementations against the same minimized fixture. Report versions, commands, expected and observed values and platforms exercised. If only one side can run, mark the other side unverified. Keep native builds and Rust tests in their own checkouts.
