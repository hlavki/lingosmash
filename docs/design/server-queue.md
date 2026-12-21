# A line in front of the llama-servers: design

Status: built on 21 December 2026, agreed with the owner the same day: a limit of 30 seconds, nothing stored on
disk, and an app that comes back by itself.

The owner's words: "would like to know how queueing will work, to prevent that no request is lost".

## What was wrong

A paragraph beyond the llama-servers' slots waited in a llama-server's own queue. It has no limit and tells nobody
how long it is. The measurement of the same day (`../research/model-servers-at-scale.md`) shows what that costs: 16
clients at four slots waited 23 s for their first word, and more clients add waiting, not speed. A client gives a
call up that sends nothing for ten minutes before the first piece, or for two minutes after it, so a long enough
queue lost requests without a word. A server that was restarted lost all of them.

## What is promised

No server can promise that it loses nothing when it crashes. So the promise is one of both sides: **every request
ends in a whole translation or in a clear answer, and the app keeps the text and asks again.**

| What happens | What the client gets |
|---|---|
| The slots are taken | A place in line, and `Waiting` every five seconds |
| The line is too long | UNAVAILABLE, "too many translations are waiting", and when to come back |
| A llama-server fails before a paragraph's first word was read | Nothing to notice: the paragraph is translated once more |
| It fails later, or none is left | UNAVAILABLE; the app asks again |
| The server is stopped | What it has is finished, for up to 60 s; the app asks again for the rest |
| The server crashes | The line is gone, and the app still has the text: it asks again |
| The client goes away | Its places in line are free at once |

A translation is whole only with its `TranslationDone`; a stream that ends without it never counts as one.

## Decisions

- **The line is the server's** (`WaitingLine`). As many paragraphs are at work as the llama-servers have slots, so
  nothing waits where it cannot be seen. A client's place is its open call.
- **Requests take turns, a paragraph each.** By request and not by API key: a small installation has one key for
  everybody, and then a turn for each key is no turn at all. How much one caller may ask is the rate limit's.
- **The limit is a time, 30 s to the first turn** (`lingosmash.queue.max-wait-seconds`; 0: none), not a number of
  requests: the same setting is right for a slow GPU and a fast one. The wait is told from how long the last
  paragraphs took, with 5 s as the guess before the first. Who was let in is never sent away.
- **UNAVAILABLE and not RESOURCE_EXHAUSTED.** Apps released before this read RESOURCE_EXHAUSTED as "too many
  requests: try again in a minute", which is not what happened; of UNAVAILABLE they show the server's own words.
- **When to come back is a trailer**, `lingosmash-retry-after`, in seconds; the rate limit sends it as well.
- **`Waiting` is a new event of the stream.** A released app ignores it, and it keeps its patience awake.
- **The app comes back by itself** (`LingoSmashServer.translate`): when it was told to, for ten minutes, or 1, 2, 4
  up to 15 s later for a minute when the server said nothing or cannot be reached. A server that is not there when
  the program starts is still told at once.
- **A translation that broke off in the middle starts again in the window**, which can take its words back. The
  command line has printed them: it ends with exit code 1, as before. It starts again three times at most: it may be
  the text itself that brings the server down.

## Refused

- **The line on disk**, or a broker. It would store the users' texts on the server, which nothing here does, for a
  text the client still has.
- **Going on from the words the client already has**, on another llama-server. The model would go on from a text
  cut in the middle of a word, and the result need not be what it writes alone.
- **The place in line in the window.** It needs a text in eight languages, and the place moves in jumps. Later, if
  people ask what the window waits for.

## Not here

- A line shared by several LingoSmash servers: each has its own.
- Turns for each caller. If one caller's many requests push the others away in spite of the rate limit, the line
  can take turns by key first.
