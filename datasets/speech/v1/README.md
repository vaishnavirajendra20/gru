# Speech test material

`study-sentences.txt` is written for this project: thirty things a student might say. `tools/make_study_speech.ps1`
speaks them with the two Windows voices; computer voices are clearer than people, so these show whether the words of
the subjects are heard, not how well a person is heard.

People's recordings are not kept here. `tools/fetch_speech_data.py` downloads them to `GRU_MODELS/speech`: the
LibriSpeech sample (CC BY 4.0) and Common Voice clips with a stated accent (CC0).
