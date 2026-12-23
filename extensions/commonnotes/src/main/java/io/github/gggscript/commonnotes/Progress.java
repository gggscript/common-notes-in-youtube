package io.github.gggscript.commonnotes;

/** How far the check of a video is, in the words the browser extension uses. */
final class Progress {
    enum Kind {
        /** Nobody checked the whole video yet. */
        UNCHECKED,
        WAITING,
        DONE,
        /** No check will ever succeed, such as for a video without captions. */
        UNREADABLE,
        FAILED
    }

    static final Progress UNCHECKED = new Progress(Kind.UNCHECKED, "Not checked yet");
    static final Progress QUEUED = new Progress(Kind.WAITING, "Waiting in line");
    static final Progress DONE = new Progress(Kind.DONE, "Checked, no notes needed");
    static final Progress FAILED = new Progress(Kind.FAILED, "The check failed");

    final Kind kind;
    final String line;

    Progress(Kind kind, String line) {
        this.kind = kind;
        this.line = line;
    }

    boolean isFinal() {
        return kind == Kind.DONE || kind == Kind.UNREADABLE || kind == Kind.FAILED;
    }

    /** What an item says about a video nobody using this phone asked about. */
    static Progress ofItem(Api.Item item) {
        if (item == null) return UNCHECKED;
        Progress unreadable = unreadable(item);
        if (unreadable != null) return unreadable;
        return item.wholePageChecked ? DONE : UNCHECKED;
    }

    /**
     * What became of a request.
     *
     * @param request Null while the request has not been picked up.
     * @param item    Null until the request is linked to an item.
     */
    static Progress ofRequest(Api.RequestStatus request, Api.Item item, int claims, int finishedClaims) {
        if (item == null) {
            return request != null && (request.status.equals("error") || request.status.equals("skipped"))
                    ? FAILED : QUEUED;
        }
        switch (item.status) {
            case "queued":
                return item.stage.equals("budget_exhausted")
                        ? new Progress(Kind.WAITING, "Today's checking budget is used up")
                        : QUEUED;
            case "processing":
                if (item.stage.equals("rating")) return new Progress(Kind.WAITING, "Filtering claims");
                if (item.stage.equals("checking") || (item.stage.isEmpty() && claims > 0)) {
                    int total = Math.max(claims, item.stageTotal);
                    return new Progress(Kind.WAITING, finishedClaims + " of " + total + " claims checked");
                }
                return new Progress(Kind.WAITING, "Extracting claims");
            case "done":
                Progress unreadable = unreadable(item);
                if (unreadable != null) return unreadable;
                return request != null && request.status.equals("error") ? FAILED : DONE;
            default:
                return FAILED;
        }
    }

    private static Progress unreadable(Api.Item item) {
        switch (item.skipReason) {
            case "no captions":
                return new Progress(Kind.UNREADABLE, "Can't be checked, no captions");
            case "age-restricted":
                return new Progress(Kind.UNREADABLE, "Can't be checked, age-restricted");
            case "image flagged":
                return new Progress(Kind.UNREADABLE, "Can't be checked");
            default:
                return null;
        }
    }
}
