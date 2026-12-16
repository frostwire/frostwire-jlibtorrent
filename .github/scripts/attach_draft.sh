#!/usr/bin/env bash
# Only replace assets on a draft for this exact build. Never overwrite a published tag.
set -euo pipefail
[[ "$TAG" =~ ^release/[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]
[[ "$GITHUB_SHA" =~ ^[0-9a-f]{40}$ ]]
tags=$(git ls-remote --tags origin "refs/tags/$TAG" "refs/tags/$TAG^{}")
if [[ -n "$tags" ]]; then
    target=$(awk 'END {print $1}' <<< "$tags")
    if [[ "$target" != "$GITHUB_SHA" ]]; then
        echo "Existing tag $TAG points to a different commit" >&2
        exit 1
    fi
fi

# A lookup error must not be treated as proof that the release is absent.
releases=$(gh api --paginate 'repos/{owner}/{repo}/releases?per_page=100' \
    --jq '.[] | select(.tag_name == env.TAG) | .id')
if [[ -z "$releases" ]]; then
    gh release create "$TAG" --draft --target "$GITHUB_SHA" --title "$TAG" \
        --notes "jlibtorrent ${TAG#release/}. Release notes to come; see changelog.txt."
fi
# Re-read after creation too. A branch name is mutable and cannot establish a match.
metadata=$(gh release view "$TAG" --json isDraft,targetCommitish,tagName)
if ! jq -e --arg tag "$TAG" --arg sha "$GITHUB_SHA" \
    '.isDraft == true and .tagName == $tag and .targetCommitish == $sha' <<< "$metadata" >/dev/null; then
    echo "Refusing to overwrite assets unless $TAG is a draft targeting $GITHUB_SHA" >&2
    exit 1
fi
gh release upload "$TAG" dist/*.jar dist/*.aar dist/SHA256SUMS.txt --clobber
