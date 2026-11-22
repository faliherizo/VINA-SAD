package ca.vinaitsolution.telesoin.domain.bdd.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.ChronologieDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.FiltreDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.HistoriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PeriodeDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Chronologie unifiée et historique du dossier » (US-417, CE-01 à CE-18), sur le domaine seul.
 * Instants fixes, à midi UTC du jour cité; les périodes commencent à minuit UTC.
 */
public class EtapesDeLaChronologieDuDossier {

    private static final Map<RubriqueDuDossier, String> NOMS = Map.of(
            RubriqueDuDossier.NOTE_D_INTERVENTION, "note", RubriqueDuDossier.FICHE_DE_FORMULAIRE, "fiche",
            RubriqueDuDossier.PLAN_D_INTERVENTION, "plan", RubriqueDuDossier.DEMANDE_DE_SERVICES, "demande",
            RubriqueDuDossier.FICHE_USAGER, "fiche de l'usager", RubriqueDuDossier.SERVICE_RENDU, "service rendu");
    private static final Map<String, IdentifiantEquipe> EQUIPES = Map.of(
            "A", new IdentifiantEquipe(new UUID(9, 1)), "B", new IdentifiantEquipe(new UUID(9, 2)));

    private final List<ElementDeChronologie> rendus = new ArrayList<>();
    private final List<ModificationDuDossier> modifications = new ArrayList<>();
    private int numero;
    private Page<ElementDeChronologie> page;
    private Page<ModificationDuDossier> pageDHistorique;
    private ElementDeChronologie origine;
    private ElementDeChronologie annotee;
    private RuntimeException refus;

    private static Instant midi(String jour) {
        return LocalDate.parse(jour).atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC);
    }

    private static Instant minuit(String jour) {
        return LocalDate.parse(jour).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private ElementDeChronologie element(RubriqueDuDossier rubrique, String titre, String effet, String consigne,
                                         String auteur, Optional<IdentifiantEquipe> equipe) {
        numero++;
        return ElementDeChronologie.de(new ElementDeChronologie.Reference("e-" + numero, rubrique),
                new ElementDeChronologie.Contenu(titre, "Visite à domicile"),
                new ElementDeChronologie.Imputation(auteur, equipe, midi(effet), midi(consigne)));
    }

    @Etantdonné("une note du {string} consignée le {string}")
    public void uneNote(String effet, String consigne) {
        rendus.add(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "Note", effet, consigne, "INF-001",
                Optional.empty()));
    }

    @Etantdonné("une note du {string} consignée le {string} par {string}")
    public void uneNoteDe(String effet, String consigne, String auteur) {
        rendus.add(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "Note", effet, consigne, auteur, Optional.empty()));
    }

    @Etantdonné("une fiche du {string} consignée le {string}")
    public void uneFiche(String effet, String consigne) {
        rendus.add(element(RubriqueDuDossier.FICHE_DE_FORMULAIRE, "Fiche", effet, consigne, "INF-001",
                Optional.empty()));
    }

    @Etantdonné("une fiche du {string} consignée le {string} par {string}")
    public void uneFicheDe(String effet, String consigne, String auteur) {
        rendus.add(element(RubriqueDuDossier.FICHE_DE_FORMULAIRE, "Fiche", effet, consigne, auteur,
                Optional.empty()));
    }

    @Etantdonné("une version de plan du {string} consignée le {string}")
    public void unPlan(String effet, String consigne) {
        rendus.add(element(RubriqueDuDossier.PLAN_D_INTERVENTION, "Plan — version 1", effet, consigne, "INF-001",
                Optional.empty()));
    }

    @Etantdonné("la même note rendue une seconde fois")
    public void laMemeNote() {
        rendus.add(rendus.get(rendus.size() - 1));
    }

    @Etantdonné("une demande du {string} de l'équipe {string}")
    public void uneDemande(String effet, String equipe) {
        rendus.add(element(RubriqueDuDossier.DEMANDE_DE_SERVICES, "Demande", effet, effet, "INS-003",
                Optional.of(EQUIPES.get(equipe))));
    }

    @Etantdonné("une fiche {string} du {string}")
    public void uneFicheIntitulee(String titre, String effet) {
        rendus.add(element(RubriqueDuDossier.FICHE_DE_FORMULAIRE, titre, effet, effet, "INF-001", Optional.empty()));
    }

    @Etantdonné("une note du {string} complétée de l'addenda {string}")
    public void uneNoteCompletee(String effet, String addenda) {
        rendus.add(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "Note", effet, effet, "INF-001", Optional.empty())
                .complete(new ComplementDElement("Addenda", addenda, "INF-001", midi(effet).plusSeconds(3600))));
    }

    @Etantdonné("{int} notes du {string} au {string}")
    public void desNotes(int nombre, String premier, String dernier) {
        LocalDate jour = LocalDate.parse(premier);
        for (int rang = 0; rang < nombre; rang++) {
            String date = jour.plusDays(rang).toString();
            rendus.add(element(RubriqueDuDossier.NOTE_D_INTERVENTION, "Note", date, date, "INF-001",
                    Optional.empty()));
        }
        assertThat(jour.plusDays(nombre - 1L)).isEqualTo(LocalDate.parse(dernier));
    }

    @Etantdonné("une demande du {string} pour le service {string}")
    public void uneDemandePourLeService(String effet, String service) {
        rendus.add(element(RubriqueDuDossier.DEMANDE_DE_SERVICES, "Demande", effet, effet, "INS-003",
                Optional.empty()).porte(Prestation.duService(valeur(service))));
    }

    @Etantdonné("un service rendu du {string} en {string} avec les tâches {string}")
    public void unServiceRendu(String effet, String service, String taches) {
        rendus.add(element(RubriqueDuDossier.SERVICE_RENDU, "Service rendu", effet, effet, "INF-001",
                Optional.empty()).porte(new Prestation(Optional.of(valeur(service)),
                Arrays.stream(taches.split(",")).map(String::strip).map(EtapesDeLaChronologieDuDossier::valeur)
                        .toList())));
    }

    /** L'identifiant d'une valeur citée est tiré de son libellé : les scénarios nomment les valeurs. */
    private static Prestation.Valeur valeur(String libelle) {
        return new Prestation.Valeur("id-" + libelle, libelle);
    }

    private static FiltreDuDossier.Objet objet(String service, String acte) {
        return new FiltreDuDossier.Objet(Optional.empty(), Optional.ofNullable(service).map(libelle -> "id-" + libelle),
                Optional.ofNullable(acte).map(libelle -> "id-" + libelle));
    }

    @Quand("la chronologie est filtrée sur le service {string}")
    public void filtrerSurLeService(String service) {
        lirePage(new FiltreDuDossier(Set.of(), null, null, objet(service, null)), new Pagination(0, 50));
    }

    @Quand("la chronologie est filtrée sur l'acte {string}")
    public void filtrerSurLActe(String acte) {
        lirePage(new FiltreDuDossier(Set.of(), null, null, objet(null, acte)), new Pagination(0, 50));
    }

    @Quand("la chronologie est filtrée sur le service {string} et l'acte {string}")
    public void filtrerSurLeServiceEtLActe(String service, String acte) {
        lirePage(new FiltreDuDossier(Set.of(), null, null, objet(service, acte)), new Pagination(0, 50));
    }

    @Quand("l'historique est filtré sur le service {string}")
    public void filtrerLHistoriqueSurLeService(String service) {
        pageDHistorique = HistoriqueDuDossier.reunir(modifications)
                .page(new FiltreDuDossier(Set.of(), null, null, objet(service, null)), new Pagination(0, 50));
    }

    @Alors("elle rend les services rendus du {string}")
    public void rendLesServicesRendusDu(String jours) {
        assertThat(page.elements()).allMatch(element -> element.rubrique() == RubriqueDuDossier.SERVICE_RENDU);
        assertThat(page.elements().stream().map(element -> element.effetA()).toList()).containsExactly(
                Arrays.stream(jours.split(",")).map(String::strip).map(EtapesDeLaChronologieDuDossier::midi)
                        .toArray(Instant[]::new));
    }

    @Alors("il ne rend aucune modification")
    public void aucuneModification() {
        assertThat(pageDHistorique.elements()).isEmpty();
    }

    @Quand("la chronologie est lue")
    public void lire() {
        lirePage(FiltreDuDossier.AUCUN, new Pagination(0, 50));
    }

    @Quand("la chronologie est filtrée sur les rubriques {string}")
    public void filtrerSurLesRubriques(String codes) {
        Set<RubriqueDuDossier> rubriques = Arrays.stream(codes.split(",")).map(String::strip)
                .map(RubriqueDuDossier::valueOf).collect(Collectors.toSet());
        lirePage(new FiltreDuDossier(rubriques, null, null, Optional.empty()), new Pagination(0, 50));
    }

    @Quand("la chronologie est filtrée du {string} avant le {string}")
    public void filtrerSurLaPeriode(String du, String avant) {
        lirePage(new FiltreDuDossier(Set.of(), periode(du, avant), null, Optional.empty()), new Pagination(0, 50));
    }

    @Quand("une période du {string} avant le {string} est construite")
    public void construireUnePeriode(String du, String avant) {
        refus = capturer(() -> periode(du, avant));
    }

    @Quand("la chronologie est filtrée sur l'auteur {string}")
    public void filtrerSurLAuteur(String auteur) {
        lirePage(new FiltreDuDossier(Set.of(), null, new FiltreDuDossier.Provenance(Optional.of(auteur),
                Optional.empty()), Optional.empty()), new Pagination(0, 50));
    }

    @Quand("la chronologie est filtrée sur l'équipe {string}")
    public void filtrerSurLEquipe(String equipe) {
        lirePage(new FiltreDuDossier(Set.of(), null, new FiltreDuDossier.Provenance(Optional.empty(),
                Optional.of(EQUIPES.get(equipe))), Optional.empty()), new Pagination(0, 50));
    }

    @Quand("la chronologie est cherchée pour {string}")
    public void chercher(String texte) {
        lirePage(new FiltreDuDossier(Set.of(), null, null, Optional.of(texte)), new Pagination(0, 50));
    }

    @Quand("un texte cherché de {int} caractères est construit")
    public void unTexteTropLong(int longueur) {
        refus = capturer(() -> new FiltreDuDossier(Set.of(), null, null, Optional.of("x".repeat(longueur))));
    }

    @Quand("la page {int} de taille {int} est lue")
    public void lireLaPage(int numeroDePage, int taille) {
        lirePage(FiltreDuDossier.AUCUN, new Pagination(numeroDePage - 1, taille));
    }

    @Quand("la chronologie est filtrée sur les notes de {string} contenant {string} du {string} avant le {string}")
    public void filtrerEnCumulant(String auteur, String texte, String du, String avant) {
        lirePage(new FiltreDuDossier(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), periode(du, avant),
                new FiltreDuDossier.Provenance(Optional.of(auteur), Optional.empty()), Optional.of(texte)),
                new Pagination(0, 50));
    }

    @Quand("la note est signalée tardive, liée à {string} et complétée d'un addenda")
    public void annoter(String lien) {
        origine = rendus.get(0);
        annotee = origine.signale(Signalement.TARDIVE).lie(lien)
                .complete(new ComplementDElement("Addenda", "Précision", "INF-001", origine.effetA()));
    }

    @Quand("un élément sans titre est construit")
    public void sansTitre() {
        refus = capturer(() -> new ElementDeChronologie.Contenu("  ", null));
    }

    @Quand("un élément sans date d'effet est construit")
    public void sansDate() {
        refus = capturer(() -> new ElementDeChronologie.Imputation("INF-001", Optional.empty(), null, Instant.EPOCH));
    }

    @Quand("un élément sans rubrique est construit")
    public void sansRubrique() {
        refus = capturer(() -> new ElementDeChronologie.Reference("e-1", null));
    }

    @Etantdonné("une modification de la fiche de l'usager le {string} par {string}")
    public void modificationDeLaFiche(String jour, String auteur) {
        modifications.add(modification(RubriqueDuDossier.FICHE_USAGER, "Fiche de l'usager — version 2", jour, auteur));
    }

    @Etantdonné("une modification d'un plan le {string} par {string}")
    public void modificationDUnPlan(String jour, String auteur) {
        modifications.add(modification(RubriqueDuDossier.PLAN_D_INTERVENTION, "Plan — version 2", jour, auteur));
    }

    @Etantdonné("une modification d'une note le {string} par {string}")
    public void modificationDUneNote(String jour, String auteur) {
        modifications.add(modification(RubriqueDuDossier.NOTE_D_INTERVENTION, "Note d'intervention", jour, auteur));
    }

    @Quand("l'historique est lu")
    public void lireLHistorique() {
        pageDHistorique = HistoriqueDuDossier.reunir(modifications).page(FiltreDuDossier.AUCUN, new Pagination(0, 50));
    }

    @Quand("l'historique est filtré sur la fiche de l'usager et l'auteur {string}")
    public void filtrerLHistorique(String auteur) {
        pageDHistorique = HistoriqueDuDossier.reunir(modifications).page(new FiltreDuDossier(
                Set.of(RubriqueDuDossier.FICHE_USAGER), null, new FiltreDuDossier.Provenance(Optional.of(auteur),
                Optional.empty()), Optional.empty()), new Pagination(0, 50));
    }

    @Quand("une modification sans auteur est construite")
    public void modificationSansAuteur() {
        refus = capturer(() -> new ModificationDuDossier(new ElementDeChronologie.Reference("m-1",
                RubriqueDuDossier.FICHE_USAGER), new ModificationDuDossier.Description("Fiche", List.of()), " ",
                Instant.EPOCH));
    }

    @Alors("elle rend dans l'ordre {string}")
    public void rendDansLOrdre(String attendus) {
        assertThat(page.elements().stream().map(element -> NOMS.get(element.rubrique())).toList())
                .containsExactly(attendus.split(",\\s*"));
    }

    @Alors("la note garde sa consignation du {string}")
    public void garderLaConsignation(String jour) {
        assertThat(page.elements()).filteredOn(element -> element.rubrique() == RubriqueDuDossier.NOTE_D_INTERVENTION)
                .singleElement().satisfies(note -> assertThat(note.imputation().consigneA()).isEqualTo(midi(jour)));
    }

    @Alors("elle compte {int} élément(s)")
    public void compter(int nombre) {
        assertThat(page.total()).isEqualTo(nombre);
    }

    @Alors("elle rend {int} éléments sur un total de {int}")
    public void rendSurUnTotal(int nombre, int total) {
        assertThat(page.elements()).hasSize(nombre);
        assertThat(page.total()).isEqualTo(total);
    }

    @Alors("le geste sur le dossier est refusé avec le message {string}")
    public void refusee(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    @Alors("la note annotée porte le signalement {string}, le lien {string} et {int} complément")
    public void annotations(String signalement, String lien, int complements) {
        assertThat(annotee.annotations().signalements()).extracting(Signalement::libelle).containsExactly(signalement);
        assertThat(annotee.annotations().lieA()).contains(lien);
        assertThat(annotee.annotations().complements()).hasSize(complements);
        assertThat(annotee.reference()).isEqualTo(origine.reference());
    }

    @Alors("la note d'origine n'a ni signalement ni complément")
    public void origineIntacte() {
        assertThat(origine.annotations().signalements()).isEmpty();
        assertThat(origine.annotations().complements()).isEmpty();
        assertThat(origine.annotations().lieA()).isEmpty();
    }

    @Alors("il rend dans l'ordre {string}")
    public void historiqueDansLOrdre(String attendus) {
        assertThat(pageDHistorique.elements().stream().map(modification -> NOMS.get(modification.rubrique())).toList())
                .containsExactly(attendus.split(",\\s*"));
    }

    private void lirePage(FiltreDuDossier filtre, Pagination pagination) {
        page = ChronologieDuDossier.reunir(rendus).page(filtre, pagination);
    }

    private static PeriodeDuDossier periode(String du, String avant) {
        return new PeriodeDuDossier(Optional.of(minuit(du)), Optional.of(minuit(avant)));
    }

    private ModificationDuDossier modification(RubriqueDuDossier rubrique, String objet, String jour, String auteur) {
        numero++;
        return new ModificationDuDossier(new ElementDeChronologie.Reference("m-" + numero, rubrique),
                new ModificationDuDossier.Description(objet, List.of("Champ : avant → après")), auteur, midi(jour));
    }

    private static RuntimeException capturer(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leve) {
            return leve;
        }
        throw new AssertionError("Le geste aurait dû être refusé.");
    }
}
