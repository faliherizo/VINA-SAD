package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueElement;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.PresentationDesFusions;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.ReseauDesFusions;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.usager.VueRegroupeeNonRetenue;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Ce qu'on montre à l'ouverture d'un dossier fusionné (critère 19.7, US-637, ADR-0243), selon la présentation que
 * l'établissement a retenue par paramètre : la <strong>redirection</strong> mène du dossier versé au dossier conservé;
 * la <strong>vue regroupée</strong> montre, au dossier conservé, le contenu des dossiers versés, chaque élément
 * étiqueté de son dossier source et des identifiants que lui ont donnés les systèmes sources.
 *
 * <p>Les droits ne changent pas : la fusion se lit sous la permission du registre, et seulement si la personne peut
 * lire le dossier conservé; la vue regroupée lit chaque dossier par la chronologie, sous ses permissions et sa portée
 * d'équipe — un dossier illisible refuse toute la vue, plutôt que de la montrer amputée sans le dire.
 */
public class ConsulterLaFusionDuDossier {

    /** Au plus autant de dossiers parcourus dans un réseau de fusions : un réseau plus grand est une anomalie. */
    static final int DOSSIERS_AU_PLUS = 50;
    private static final Comparator<VueElementRegroupe> PLUS_RECENT_D_ABORD = Comparator.comparing(
            (VueElementRegroupe regroupe) -> Optional.ofNullable(regroupe.element().effetA()).orElse(Instant.MIN))
            .reversed();

    /** Ce que la fusion lit : les doublons décidés, le registre, les fiches et le référentiel des systèmes sources. */
    public record Sources(DepotDoublonsDUsagers doublons, DepotUsagers usagers, DepotFichesUsager fiches,
                          ConsulterLesReferentiels referentiels) {
    }

    /** Un identifiant donné au dossier par un système source : le système en clair, et la valeur. */
    public record VueIdentifiantSource(String systeme, String valeur) {
    }

    /** Un dossier de la fusion, tel qu'il s'étiquette : qui, son NAM, sa provenance et ses identifiants sources. */
    public record VueDossierFusionne(String identifiant, String nomAffichage, String nam, String source,
                                     String libelleSource, List<VueIdentifiantSource> identifiantsSources) {
    }

    /**
     * @param presentation    « redirection » ou « vue-regroupee », celle que l'établissement a retenue
     * @param demande         le dossier ouvert
     * @param conserve        le dossier qui demeure : le dossier ouvert s'il n'a été versé dans aucun autre
     * @param demandeEstVerse vrai si le dossier ouvert a été versé dans le dossier conservé
     * @param verses          les dossiers versés dans le dossier conservé que la personne peut lire
     */
    public record VueFusion(String presentation, String demande, VueDossierFusionne conserve, boolean demandeEstVerse,
                            List<VueDossierFusionne> verses) {
    }

    /** Un élément de la vue regroupée, étiqueté de son dossier source; un élément d'un dossier versé est en lecture. */
    public record VueElementRegroupe(VueDossierFusionne dossierSource, boolean enLectureSeule, VueElement element) {
    }

    private final Sources sources;
    private final PresentationsDesFusions presentations;
    private final ConsulterLeDossierChronologique chronologie;

    public ConsulterLaFusionDuDossier(Sources sources, PresentationsDesFusions presentations,
                                      ConsulterLeDossierChronologique chronologie) {
        this.sources = sources;
        this.presentations = presentations;
        this.chronologie = chronologie;
    }

    /** La fusion autour du dossier ouvert : le dossier conservé, et les dossiers qui y sont versés. */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public VueFusion fusion(ContexteAutorisation contexte, IdentifiantUsager dossier) {
        contexte.exigerPermission("usager.usagers.consulter", Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE);
        return resoudre(contexte, dossier);
    }

    /**
     * La vue regroupée du dossier conservé, plus récents d'abord : ses propres éléments, puis ceux de chaque dossier
     * versé, en lecture seule. Refusée si l'établissement a retenu la redirection.
     */
    @Journalise(ActeJournalise.CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER)
    public Page<VueElementRegroupe> vueRegroupee(ContexteAutorisation contexte, IdentifiantUsager dossier,
                                                 Pagination pagination) {
        if (presentations.retenue(contexte.etablissement()) != PresentationDesFusions.VUE_REGROUPEE) {
            throw new VueRegroupeeNonRetenue();
        }
        VueFusion fusion = resoudre(contexte, dossier);
        List<VueElementRegroupe> elements = Stream.concat(Stream.of(fusion.conserve()), fusion.verses().stream())
                .flatMap(source -> elementsDe(contexte, source, !source.equals(fusion.conserve())))
                .sorted(PLUS_RECENT_D_ABORD).toList();
        int debut = Math.min(pagination.decalage(), elements.size());
        int fin = Math.min(debut + pagination.taillePage(), elements.size());
        return Page.de(elements.subList(debut, fin), pagination, elements.size());
    }

    private VueFusion resoudre(ContexteAutorisation contexte, IdentifiantUsager dossier) {
        Usager demande = sources.usagers().parIdentifiant(contexte, dossier)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.dossier-fusionne-introuvable",
                        "Dossier introuvable."));
        ReseauDesFusions reseau = reseau(contexte, dossier);
        IdentifiantUsager conserve = reseau.conserveDe(dossier);
        Usager leConserve = conserve.equals(dossier) ? demande : sources.usagers().parIdentifiant(contexte, conserve)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.usager.dossier-conserve-introuvable",
                        "Ce dossier a été versé dans un dossier que vous ne pouvez pas consulter."));
        ValeursDeLaFiche systemes = ValeursDeLaFiche.charger(sources.referentiels(), contexte.etablissement(),
                List.of(ReferentielsDeLaFiche.SYSTEME_SOURCE));
        List<VueDossierFusionne> verses = reseau.versesDans(conserve).stream()
                .flatMap(verse -> sources.usagers().parIdentifiant(contexte, verse).stream())
                .map(usager -> vue(contexte, usager, systemes)).toList();
        return new VueFusion(presentations.retenue(contexte.etablissement()).code(), dossier.toString(),
                vue(contexte, leConserve, systemes), !conserve.equals(dossier), verses);
    }

    /** Le réseau des fusions qui touchent ce dossier, lu de proche en proche, borné à {@value #DOSSIERS_AU_PLUS}. */
    private ReseauDesFusions reseau(ContexteAutorisation contexte, IdentifiantUsager dossier) {
        Set<IdentifiantUsager> lus = new HashSet<>();
        Set<DoublonDUsagers> fusions = new HashSet<>();
        Deque<IdentifiantUsager> aLire = new ArrayDeque<>(List.of(dossier));
        while (!aLire.isEmpty() && lus.size() < DOSSIERS_AU_PLUS) {
            IdentifiantUsager courant = aLire.poll();
            if (lus.add(courant)) {
                ReseauDesFusions autour = new ReseauDesFusions(sources.doublons().quiNomment(contexte, courant));
                fusions.addAll(autour.fusions());
                aLire.addAll(autour.voisinsDe(courant));
            }
        }
        return new ReseauDesFusions(new ArrayList<>(fusions));
    }

    private VueDossierFusionne vue(ContexteAutorisation contexte, Usager usager, ValeursDeLaFiche systemes) {
        List<VueIdentifiantSource> identifiants = sources.fiches().deLUsager(contexte, usager.identifiant())
                .map(FicheUsager::contenu).stream().flatMap(contenu -> contenu.identifiantsSources().stream())
                .map(source -> new VueIdentifiantSource(systemes.libelle(source.systeme()), source.valeur())).toList();
        return new VueDossierFusionne(usager.identifiant().toString(), usager.nomAffichage(), usager.nam().formate(),
                usager.source().name(), usager.source().libelle(), identifiants);
    }

    private Stream<VueElementRegroupe> elementsDe(ContexteAutorisation contexte, VueDossierFusionne source,
                                                  boolean enLectureSeule) {
        return chronologie.chronologie(contexte, IdentifiantUsager.de(source.identifiant()),
                        ConsulterLeDossierChronologique.Criteres.AUCUN,
                        new Pagination(0, Pagination.TAILLE_MAXIMALE)).page().elements().stream()
                .map(element -> new VueElementRegroupe(source, enLectureSeule, element));
    }
}
