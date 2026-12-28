# ai/cloud

Claude and OpenAI behind `CloudClient`, over `HttpURLConnection`, with the user's own key. Used only when the user has
added a key and switched it on; see `DECISION_LOG.md` D-128. This is the only code in the app that uses the network.
