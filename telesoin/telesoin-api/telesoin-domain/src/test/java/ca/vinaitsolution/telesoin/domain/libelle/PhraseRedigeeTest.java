package ca.vinaitsolution.telesoin.domain.libelle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Phrase composée de données, rendue dans la langue du lecteur (critère 1.2, ADR-0123)")
class PhraseRedigeeTest {

    private final PhraseRedigee resolution = PhraseRedigee.de("phrase.chronologie.resolution",
            "Résolution — {{probleme}}", "probleme", "Diabète de type 2");

    @Test
    @DisplayName("le français est le gabarit du code, rempli des données, mot pour mot")
    void francais() {
        assertThat(resolution.enFrancais()).isEqualTo("Résolution — Diabète de type 2");
        assertThat(resolution.cle()).isEqualTo(new CleDeLibelle("phrase.chronologie.resolution"));
    }

    @Test
    @DisplayName("une traduction reçoit les mêmes données, même placées ailleurs ou répétées")
    void traduction() {
        assertThat(resolution.selon("Resolution — {{probleme}}")).isEqualTo("Resolution — Diabète de type 2");
        assertThat(resolution.selon("{{ probleme }} ({{probleme}}) resolved"))
                .isEqualTo("Diabète de type 2 (Diabète de type 2) resolved");
    }

    @Test
    @DisplayName("une donnée qui contient « $ » ou des accolades est écrite telle quelle, jamais interprétée")
    void donneesLitterales() {
        PhraseRedigee phrase = PhraseRedigee.de("phrase.essai.cout", "Coût : {{montant}}", "montant", "$1 {{x}}");

        assertThat(phrase.enFrancais()).isEqualTo("Coût : $1 {{x}}");
    }

    @Test
    @DisplayName("un paramètre que la phrase ne porte pas reste écrit, plutôt qu'effacé")
    void parametreInconnu() {
        assertThat(resolution.selon("Resolved {{inconnu}}")).isEqualTo("Resolved {{inconnu}}");
    }

    @Test
    @DisplayName("les paramètres sont copiés : la phrase ne change plus une fois composée; clé et gabarit exigés")
    void immuable() {
        Map<String, String> parametres = new HashMap<>(Map.of("probleme", "Asthme"));
        PhraseRedigee phrase = new PhraseRedigee(new CleDeLibelle("phrase.essai.titre"), "{{probleme}}", parametres);
        parametres.put("probleme", "Autre");

        assertThat(phrase.enFrancais()).isEqualTo("Asthme");
        assertThatThrownBy(() -> new PhraseRedigee(null, "x", Map.of())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PhraseRedigee(phrase.cle(), null, Map.of()))
                .isInstanceOf(NullPointerException.class);
    }
}
