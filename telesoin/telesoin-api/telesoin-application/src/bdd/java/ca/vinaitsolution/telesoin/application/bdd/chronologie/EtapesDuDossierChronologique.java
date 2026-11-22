package ca.vinaitsolution.telesoin.application.bdd.chronologie;

import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.GRILLE;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ConsignationDEssai.MAINTENANT;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.Criteres;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.Resultat;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueElement;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueModification;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique.VueRubrique;
import ca.vinaitsolution.telesoin.application.doubles.DossierChronologiqueDEssai;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Étapes de « Chronologie unifiée et historique du dossier selon les droits de chaque rubrique » (US-417,
 * CE-01 à CE-13), sur le banc {@link DossierChronologiqueDEssai}. Aujourd'hui : le 19 novembre 2026, midi
 * UTC; l'établissement est à Toronto.
 */
public class EtapesDuDossierChronologique {

    private static final Pagination TOUT = new Pagination(0, 200);
    private static final Map<String, IdentifiantEquipe> EQUIPES = Map.of("Nord", DossierChronologiqueDEssai.NORD,
            "Sud", DossierChronologiqueDEssai.SUD);

    private DossierChronologiqueDEssai essai;
    private String note;
    private String noteDuService;
    private String rectification;
    private Resultat<VueElement> chronologie;
    private Resultat<VueModification> historique;
    private RuntimeException refus;

    private static ContexteAutorisation avec(String qui, String... permissions) {
        return new ContexteAutorisation(qui, ICI, Set.of(), Set.of(), Set.of(permissions));
    }

    @Etantdonné("le dossier de Rita Tremblay, usagère suivie")
    public void dossier() {
        essai = new DossierChronologiqueDEssai();
    }

    @Etantdonné("au dossier une note d'intervention réalisée il y a {int} heures")
    public void noteRecente(int heures) {
        note = essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofHours(heures)));
    }

    @Etantdonné("au dossier une note d'intervention réalisée il y a {int} heures au titre du service {string}")
    public void noteDuService(int heures, String service) {
        noteDuService = essai.banc.consignerAuService(essai.infirmiere, "APPEL_TELEPHONIQUE", service,
                MAINTENANT.minus(Duration.ofHours(heures)));
    }

    @Etantdonné("au dossier une note d'intervention réalisée il y a {int} jours, rectifiée pour {string} et complétée d'un addenda")
    public void noteRectifiee(int jours, String motif) {
        note = essai.banc.consigner(essai.infirmiere, "APPEL_TELEPHONIQUE", MAINTENANT.minus(Duration.ofDays(jours)));
        rectification = essai.banc.documenter.rectifier(essai.infirmiere, note,
                new DocumenterUneIntervention.Rectification("Texte corrigé", motif));
        essai.banc.documenter.completer(essai.infirmiere, note, "Résultat de laboratoire reçu.");
    }

    @Etantdonné("au dossier une version de plan en vigueur depuis le {string}")
    public void plan(String jour) {
        essai.plan(LocalDate.parse(jour), null);
    }

    @Etantdonné("au dossier une version de plan révisée pour {string}")
    public void planRevise(String motif) {
        essai.plan(LocalDate.of(2026, 11, 1), motif);
    }

    @Etantdonné("au dossier un problème de santé constaté il y a {int} jours")
    public void probleme(int jours) {
        essai.probleme("Plaie de pression au talon", MAINTENANT.minus(Duration.ofDays(jours)));
    }

    @Etantdonné("au dossier une fiche de formulaire remplie")
    public void fiche() {
        essai.banc.remplir.remplir(essai.infirmiere, new RemplirUnFormulaire.Commande(essai.rita, GRILLE,
                Map.of("CHUTE", "NON")));
    }

    @Etantdonné("au dossier une demande de services de l'équipe {string}")
    public void demande(String equipe) {
        essai.demande(EQUIPES.get(equipe), "Demande de l'équipe " + equipe);
    }

    @Etantdonné("le module {string} inactif pour l'établissement")
    public void moduleInactif(String module) {
        essai.modulesInactifs.add(new CleDeModule(module));
    }

    @Etantdonné("au dossier une visite planifiée le {string} annulée pour {string}")
    public void visiteAnnulee(String jour, String motif) {
        essai.visite(LocalDate.parse(jour), motif);
    }

    @Etantdonné("au dossier des notes réalisées les {string} à minuit")
    public void notesAMinuit(String jours) {
        Arrays.stream(jours.split(",\\s*")).forEach(jour -> essai.banc.consigner(essai.infirmiere,
                "APPEL_TELEPHONIQUE", LocalDate.parse(jour).atStartOfDay(DossierChronologiqueDEssai.TORONTO)
                        .toInstant()));
    }

    @Etantdonné("la fiche de l'usagère modifiée il y a {int} jours par l'inscription")
    public void ficheModifiee(int jours) {
        essai.ficheModifiee(MAINTENANT.minus(Duration.ofDays(jours)));
    }

    @Quand("l'intervenante lit la chronologie du dossier")
    public void intervenanteLit() {
        lire(essai.infirmiere, Criteres.AUCUN);
    }

    @Quand("le pilotage lit la chronologie du dossier")
    public void piloteLit() {
        lire(essai.pilote, Criteres.AUCUN);
    }

    @Quand("une personne qui lit le dossier de santé sans remplir de formulaires lit la chronologie du dossier")
    public void sansFormulaires() {
        lire(avec("inf.essai", "usager.chronologie.consulter", "dossier-sante.dossier.consulter"), Criteres.AUCUN);
    }

    @Quand("une intervenante de l'équipe Nord, limitée à ses équipes, lit la chronologie du dossier")
    public void limiteeASesEquipes() {
        lire(avec("inf.essai", "usager.chronologie.consulter", "demandes.demandes.consulter")
                .avecPortee(Set.of("demandes.demandes.consulter")), Criteres.AUCUN);
    }

    @Quand("une personne sans la permission de la chronologie la lit")
    public void sansPermission() {
        lire(avec("inf.essai", "dossier-sante.dossier.consulter"), Criteres.AUCUN);
    }

    @Quand("le pilotage d'un autre établissement lit la chronologie du dossier")
    public void autreEtablissement() {
        lire(new ContexteAutorisation("pilote.essai", IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(),
                Set.of(Role.ROLE_TS_PILOTAGE)), Criteres.AUCUN);
    }

    @Quand("le pilotage lit la chronologie du dossier du {string} au {string}")
    public void periode(String du, String au) {
        lire(essai.pilote, new Criteres(Set.of(), LocalDate.parse(du), LocalDate.parse(au), null, null, null));
    }

    @Quand("le pilotage filtre la chronologie du dossier sur la rubrique {string}")
    public void rubriqueInconnue(String rubrique) {
        lire(essai.pilote, new Criteres(Set.of(rubrique), null, null, null, null, null));
    }

    @Quand("l'intervenante filtre la chronologie du dossier sur le service {string}")
    public void parService(String libelle) {
        String service = essai.dossier.chronologie(essai.infirmiere, essai.rita, Criteres.AUCUN, TOUT).services()
                .stream().filter(offert -> offert.libelle().equals(libelle)).findFirst().orElseThrow().identifiant();
        lire(essai.infirmiere, new Criteres(Set.of(), null, null, null, null, null, service, null));
    }

    @Alors("la chronologie ne retient que la note du service {string}")
    public void seuleLaNoteDuService(String libelle) {
        assertThat(chronologie.page().elements()).singleElement().satisfies(element -> {
            assertThat(element.identifiant()).isEqualTo(noteDuService);
            assertThat(element.service().libelle()).isEqualTo(libelle);
        });
    }

    @Quand("l'intervenante lit l'historique du dossier")
    public void historique() {
        historique = essai.dossier.historique(essai.infirmiere, essai.rita, Criteres.AUCUN, TOUT);
    }

    @Quand("l'intervenante lit l'historique du dossier filtré sur {string}")
    public void historiqueFiltre(String rubrique) {
        historique = essai.dossier.historique(essai.infirmiere, essai.rita,
                new Criteres(Set.of(rubrique), null, null, null, null, null), TOUT);
    }

    private void lire(ContexteAutorisation qui, Criteres criteres) {
        refus = null;
        try {
            chronologie = essai.dossier.chronologie(qui, essai.rita, criteres, TOUT);
        } catch (RuntimeException leve) {
            refus = leve;
        }
    }

    @Alors("la chronologie montre dans l'ordre {string}")
    public void ordre(String rubriques) {
        assertThat(chronologie.page().elements()).extracting(VueElement::rubrique)
                .containsExactly(rubriques.split(",\\s*"));
    }

    @Alors("la rubrique {string} est offerte en filtre")
    public void offerte(String rubrique) {
        assertThat(chronologie.rubriques()).extracting(VueRubrique::code).contains(rubrique);
    }

    @Alors("la rubrique {string} n'est pas offerte en filtre")
    public void nonOfferte(String rubrique) {
        assertThat(chronologie.rubriques()).extracting(VueRubrique::code).doesNotContain(rubrique);
    }

    @Alors("la chronologie ne montre aucune {string}")
    public void aucune(String rubrique) {
        assertThat(chronologie.page().elements()).extracting(VueElement::rubrique).doesNotContain(rubrique);
    }

    @Alors("la note d'origine est signalée {string} et porte {int} addenda")
    public void noteDOrigine(String signalements, int addenda) {
        VueElement originale = element(note);
        assertThat(originale.signalements()).containsExactly(signalements.split(",\\s*"));
        assertThat(originale.complements()).hasSize(addenda);
    }

    @Alors("la rectification renvoie à la note d'origine avec le motif {string}")
    public void rectification(String motif) {
        VueElement rectificative = element(rectification);
        assertThat(rectificative.lieA()).isEqualTo(note);
        assertThat(rectificative.complements()).extracting(ConsulterLeDossierChronologique.VueComplement::texte)
                .containsExactly(motif);
    }

    @Alors("la chronologie compte {int} élément(s)")
    public void compte(int nombre) {
        assertThat(refus).isNull();
        assertThat(chronologie.page().total()).isEqualTo(nombre);
    }

    @Alors("la chronologie montre l'élément {string} signalé {string}")
    public void signale(String titre, String signalement) {
        assertThat(chronologie.page().elements()).filteredOn(element -> element.titre().equals(titre)).singleElement()
                .satisfies(element -> assertThat(element.signalements()).containsExactly(signalement));
    }

    @Alors("la lecture du dossier est refusée faute de droit")
    public void refuseeFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("le dossier est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("le filtre du dossier est refusé")
    public void filtreRefuse() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class);
    }

    @Alors("l'historique montre les rubriques {string}, la plus récente d'abord")
    public void rubriquesDeLHistorique(String rubriques) {
        assertThat(historique.page().elements()).extracting(VueModification::rubrique).containsAll(
                List.of(rubriques.split(",\\s*"))).allMatch(List.of(rubriques.split(",\\s*"))::contains);
        assertThat(historique.page().elements()).extracting(VueModification::consigneeA)
                .isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Alors("la fiche y figure avec le changement {string} par {string}")
    public void ficheDansLHistorique(String changement, String auteur) {
        assertThat(historique.page().elements()).filteredOn(ligne -> ligne.rubrique().equals("FICHE_USAGER"))
                .singleElement().satisfies(ligne -> {
                    assertThat(ligne.changements()).contains(changement);
                    assertThat(ligne.auteur()).isEqualTo(auteur);
                });
    }

    @Alors("la chronologie et l'historique du dossier sont journalisés par des actes dédiés")
    public void journalises() throws NoSuchMethodException {
        Class<?>[] parametres = {ContexteAutorisation.class, IdentifiantUsager.class, Criteres.class,
                Pagination.class};
        assertThat(ConsulterLeDossierChronologique.class.getMethod("chronologie", parametres)
                .getAnnotation(Journalise.class).value()).isEqualTo(ActeJournalise.CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER);
        assertThat(ConsulterLeDossierChronologique.class.getMethod("historique", parametres)
                .getAnnotation(Journalise.class).value()).isEqualTo(ActeJournalise.CONSULTER_L_HISTORIQUE_DU_DOSSIER);
    }

    private VueElement element(String identifiant) {
        return chronologie.page().elements().stream().filter(element -> element.identifiant().equals(identifiant))
                .findFirst().orElseThrow();
    }
}
