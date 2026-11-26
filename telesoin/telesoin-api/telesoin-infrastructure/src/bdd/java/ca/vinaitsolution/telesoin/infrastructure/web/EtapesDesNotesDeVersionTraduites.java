package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Étapes de « Notes de version dans la langue choisie » (US-489, CE-01 à CE-03). */
public class EtapesDesNotesDeVersionTraduites {

    private String titre;
    private String titreAnglais;
    private ElementDeNote element;
    private NouveautesController.VueNoteDeVersion vue;

    @Etantdonné("une note titrée {string} en français et {string} en anglais")
    public void note(String francais, String anglais) {
        titre = francais;
        titreAnglais = anglais;
    }

    @Et("un élément {string} traduit par {string}")
    public void elementTraduit(String texte, String anglais) {
        element = new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, texte, anglais);
    }

    @Et("un élément {string} sans version anglaise")
    public void elementFrancais(String texte) {
        element = new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, texte);
    }

    @Quand("on la lit en {string}")
    public void lire(String langue) {
        NoteDeVersion note = NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote("2.5", titre,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), List.of(element), titreAnglais),
                new NoteDeVersion.Signature("exploitation.a", Instant.EPOCH));
        vue = NouveautesController.VueNoteDeVersion.de(note, LocalDate.of(2026, 12, 2), new LangueDeLibelle(langue));
    }

    @Alors("elle s'intitule {string} et dit {string}")
    public void titreEtTexte(String attendu, String texte) {
        assertThat(vue.titre()).isEqualTo(attendu);
        assertThat(vue.elements()).extracting(NouveautesController.VueElementDeNote::texte).containsExactly(texte);
    }

    @Alors("elle se déclare en {string}")
    public void langue(String langue) {
        assertThat(vue.langue()).isEqualTo(langue);
    }
}
