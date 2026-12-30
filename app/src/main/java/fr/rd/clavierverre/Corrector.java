package fr.rd.clavierverre;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.textservice.SentenceSuggestionsInfo;
import android.view.textservice.SpellCheckerSession;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;
import android.view.textservice.TextServicesManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Suggestions et correction à partir du correcteur orthographique installé sur le téléphone.
final class Corrector implements SpellCheckerSession.SpellCheckerSessionListener {
    interface Display { void show(List<String> words); }

    private static final Pattern LAST_WORD = Pattern.compile("[\\p{L}][\\p{L}'’-]*$");

    private final KeyboardService service;
    private final Display display;
    private final SpellCheckerSession session;
    private String asked = "", typo, fix, undoFrom, undoTo;

    Corrector(KeyboardService service, Display display) {
        this.service = service;
        this.display = display;
        TextServicesManager manager = service.getSystemService(TextServicesManager.class);
        session = manager.newSpellCheckerSession(null, Locale.FRANCE, this, false);
    }

    void close() {
        if (session != null) session.close();
    }

    // Jamais dans les mots de passe, adresses, ni les champs qui le refusent.
    private boolean allowed() {
        EditorInfo info = service.getCurrentInputEditorInfo();
        if (info == null || (info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT
                || (info.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) return false;
        int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
        return variation != InputType.TYPE_TEXT_VARIATION_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                && variation != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                && variation != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                && variation != InputType.TYPE_TEXT_VARIATION_URI;
    }

    private String currentWord() {
        InputConnection ic = service.getCurrentInputConnection();
        if (ic == null) return "";
        CharSequence before = ic.getTextBeforeCursor(48, 0);
        if (before == null) return "";
        Matcher m = LAST_WORD.matcher(before);
        return m.find() ? m.group() : "";
    }

    void update() {
        String word = currentWord();
        boolean wanted = Prefs.get(service, Prefs.SUGGEST) == 1
                || Prefs.get(service, Prefs.AUTOCORRECT) == 1;
        if (session == null || !wanted || !allowed() || word.length() < 2) {
            asked = "";
            typo = null;
            display.show(new ArrayList<>());
        } else if (!word.equals(asked)) {
            asked = word;
            typo = null;
            session.getSentenceSuggestions(new TextInfo[]{new TextInfo(word)}, 4);
        }
    }

    @Override
    public void onGetSentenceSuggestions(SentenceSuggestionsInfo[] results) {
        String word = currentWord();
        // Réponse arrivée trop tard : le mot a changé entre-temps.
        if (!word.equals(asked) || results == null || results.length == 0 || results[0] == null
                || results[0].getSuggestionsCount() == 0) return;
        SuggestionsInfo info = results[0].getSuggestionsInfoAt(0);
        List<String> words = new ArrayList<>();
        for (int i = 0; i < info.getSuggestionsCount() && words.size() < 3; i++) {
            String s = info.getSuggestionAt(i);
            if (Character.isUpperCase(word.charAt(0)) && !s.isEmpty()) {
                s = Character.toUpperCase(s.charAt(0)) + s.substring(1);
            }
            words.add(s);
        }
        int flags = info.getSuggestionsAttributes();
        boolean wrong = (flags & SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO) != 0
                && (flags & SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY) == 0;
        if (wrong && !words.isEmpty()) {
            typo = word;
            fix = words.get(0);
        }
        if (Prefs.get(service, Prefs.SUGGEST) == 1) display.show(words);
    }

    @Override
    public void onGetSuggestions(SuggestionsInfo[] results) { }

    void pick(String suggestion) {
        InputConnection ic = service.getCurrentInputConnection();
        String word = currentWord();
        if (ic == null || word.isEmpty()) return;
        ic.beginBatchEdit();
        ic.deleteSurroundingText(word.length(), 0);
        ic.commitText(suggestion + " ", 1);
        ic.endBatchEdit();
        undoFrom = null;
    }

    // Appelé juste avant d'insérer un espace ou une ponctuation.
    void correct(String separator) {
        undoFrom = null;
        InputConnection ic = service.getCurrentInputConnection();
        if (ic == null || Prefs.get(service, Prefs.AUTOCORRECT) != 1
                || typo == null || !typo.equals(currentWord())) return;
        ic.deleteSurroundingText(typo.length(), 0);
        ic.commitText(fix, 1);
        undoFrom = fix + separator;
        undoTo = typo + separator;
        typo = null;
    }

    // Effacer juste après une correction rend le mot tapé.
    boolean undo() {
        InputConnection ic = service.getCurrentInputConnection();
        if (ic == null || undoFrom == null) return false;
        String from = undoFrom;
        undoFrom = null;
        CharSequence before = ic.getTextBeforeCursor(from.length(), 0);
        if (before == null || !from.contentEquals(before)) return false;
        ic.beginBatchEdit();
        ic.deleteSurroundingText(from.length(), 0);
        ic.commitText(undoTo, 1);
        ic.endBatchEdit();
        asked = currentWord();
        return true;
    }
}
