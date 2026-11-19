package ca.vinaitsolution.telesoin.domain.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.EtatDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Étapes de « Note de version publiée avant la mise à jour » (lot TI 16, CE-01 à CE-06). Les instants
 * sont fixes : le domaine ne lit aucune horloge.
 */
public class EtapesDeLaNoteDeVersion {

    private static final NoteDeVersion.Signature GESTE =
            new NoteDeVersion.Signature("exploitation.a", Instant.parse("2026-11-20T15:00:00Z"));

    private String numero;
    private LocalDate parution;
    private LocalDate effet;
    private NoteDeVersion note;
    private final List<Throwable> refus = new ArrayList<>();

    @Etantdonné("une note pour la version {string} qui paraît le {string} et prend effet le {string}")
    public void note(String version, String parait, String prendEffet) {
        numero = version;
        parution = LocalDate.parse(parait);
        effet = LocalDate.parse(prendEffet);
    }

    @Quand("l'exploitation la rédige avec ces éléments :")
    public void rediger(DataTable elements) {
        note = rediger(elements.asMaps().stream().map(ligne -> new ElementDeNote(
                RubriqueDeNote.valueOf(ligne.get("rubrique")), PublicDeLaNote.valueOf(ligne.get("public")),
                ligne.get("texte"))).toList());
    }

    @Quand("l'exploitation rédige une note qui paraît le {string} et prend effet le {string}")
    public void redigerAvecDates(String parait, String prendEffet) {
        refus.add(catchThrowable(() -> new ContenuDeLaNote(numero, "Version " + numero, LocalDate.parse(parait),
                LocalDate.parse(prendEffet), List.of())));
    }

    @Etantdonné("la note rédigée avec une nouveauté")
    public void avecUneNouveaute() {
        note = rediger(List.of(new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS,
                "Export des données en JSON Lines")));
    }

    @Etantdonné("la note rédigée avec une seule action attendue")
    public void avecUneAction() {
        note = rediger(List.of(new ElementDeNote(RubriqueDeNote.ACTION_ATTENDUE, PublicDeLaNote.ADMINISTRATEURS,
                "Relire le dictionnaire de données")));
    }

    @Etantdonné("la note publiée le {string}")
    public void publiee(String jour) {
        note = note.publier(GESTE, LocalDate.parse(jour));
    }

    @Quand("l'exploitation la publie le {string}")
    public void publier(String jour) {
        refus.add(catchThrowable(() -> note = note.publier(GESTE, LocalDate.parse(jour))));
    }

    @Quand("l'exploitation tente de la modifier puis de la republier")
    public void modifierPuisRepublier() {
        refus.add(catchThrowable(() -> note.modifier(note.contenu())));
        refus.add(catchThrowable(() -> note.publier(GESTE, parution)));
    }

    @Alors("la note est un brouillon de {int} éléments")
    public void brouillon(int elements) {
        assertThat(note.etat()).isEqualTo(EtatDeLaNote.BROUILLON);
        assertThat(note.contenu().elements()).hasSize(elements);
    }

    @Alors("l'élément {int} est une action attendue des administrateurs")
    public void actionDesAdministrateurs(int rang) {
        ElementDeNote element = note.contenu().elements().get(rang - 1);
        assertThat(element.rubrique()).isEqualTo(RubriqueDeNote.ACTION_ATTENDUE);
        assertThat(element.publicVise()).isEqualTo(PublicDeLaNote.ADMINISTRATEURS);
    }

    @Alors("la note est publiée")
    public void estPubliee() {
        assertThat(note.etat()).isEqualTo(EtatDeLaNote.PUBLIEE);
        assertThat(refus).containsOnlyNulls();
    }

    @Alors("la note paraît le {string}")
    public void parait(String jour) {
        assertThat(note.estParueLe(LocalDate.parse(jour))).isTrue();
    }

    @Alors("la note ne paraît pas le {string}")
    public void neParaitPas(String jour) {
        assertThat(note.estParueLe(LocalDate.parse(jour))).isFalse();
    }

    @Alors("la mise à jour est en vigueur le {string}")
    public void enVigueur(String jour) {
        assertThat(note.estEnVigueurLe(LocalDate.parse(jour))).isTrue();
    }

    @Alors("la mise à jour n'est pas en vigueur le {string}")
    public void pasEnVigueur(String jour) {
        assertThat(note.estEnVigueurLe(LocalDate.parse(jour))).isFalse();
    }

    @Alors("la rédaction est refusée")
    public void redactionRefusee() {
        assertThat(refus).singleElement().isInstanceOf(NoteDeVersionInvalide.class);
    }

    @Alors("la publication est refusée")
    public void publicationRefusee() {
        assertThat(refus).singleElement().isInstanceOf(NoteDeVersionInvalide.class);
        assertThat(note.etat()).isEqualTo(EtatDeLaNote.BROUILLON);
    }

    @Alors("les deux gestes sont refusés")
    public void deuxRefus() {
        assertThat(refus).hasSize(2).allSatisfy(echec -> assertThat(echec).isInstanceOf(NoteDeVersionInvalide.class));
    }

    private NoteDeVersion rediger(List<ElementDeNote> elements) {
        return NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote(numero, "Version " + numero, parution,
                effet, elements), GESTE);
    }
}
