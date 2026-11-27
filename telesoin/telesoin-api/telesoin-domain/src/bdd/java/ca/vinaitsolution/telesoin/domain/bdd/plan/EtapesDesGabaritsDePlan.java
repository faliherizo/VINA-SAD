package ca.vinaitsolution.telesoin.domain.bdd.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.ComparaisonDeVersions;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Gabarits de plan administrables par type » (US-536, CE-01 à CE-13, ADR-0142). Les dates et instants
 * sont fixes : le domaine ne lit aucune horloge.
 */
public class EtapesDesGabaritsDePlan {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantValeur TYPE = new IdentifiantValeur(
            UUID.fromString("33333333-3333-4333-8333-333333333333"));
    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant INSTANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final SignatureDeVersion PILOTE = new SignatureDeVersion("pilote", INSTANT);
    private static final EntreeDeRegistre.Visa VISA = new EntreeDeRegistre.Visa(JOUR, "JT");

    private final Map<String, GabaritDePlan> gabarits = new HashMap<>();
    private GabaritDePlan importe;
    private PlanDIntervention plan;
    private VersionDuPlan version;
    private Throwable refus;

    private static Libelles nom(String francais) {
        return new Libelles(francais, null);
    }

    private static ChampDuGabarit champ(String code, String libelle, NatureDeChamp nature, boolean obligatoire) {
        return new ChampDuGabarit(code, nom(libelle), nature, obligatoire);
    }

    private static GabaritDePlan.Definition definition(SectionDuGabarit... sections) {
        return new GabaritDePlan.Definition(new GabaritDePlan.Presentation(nom("Gabarit d'essai"),
                Optional.of("Structure publique"), true), List.of(sections));
    }

    private static GabaritDePlan definir(String code, Optional<GabaritDePlan> precedent,
                                         GabaritDePlan.Definition definition) {
        return GabaritDePlan.definir(UUID.randomUUID(), ICI, code, definition, precedent, PILOTE);
    }

    private static GabaritDePlan.Definition pti() {
        return definition(
                new SectionDuGabarit("constats", nom("Constats d'évaluation"), NatureDeSection.REGISTRE, true,
                        List.of(champ("probleme", "Problème ou besoin prioritaire", NatureDeChamp.TEXTE, true)),
                        Optional.of(nom("Résolu / satisfait"))),
                new SectionDuGabarit("directives", nom("Directives infirmières"), NatureDeSection.REGISTRE, false,
                        List.of(champ("directive", "Directive", NatureDeChamp.TEXTE, true)),
                        Optional.of(nom("Cessée"))));
    }

    private static SectionDuGabarit elements(ChampDuGabarit... champs) {
        return new SectionDuGabarit("besoins", nom("Besoins et objectifs"), NatureDeSection.ELEMENTS, true,
                List.of(champs), Optional.empty());
    }

    private static TypeDePlan type() {
        return new TypeDePlan(TYPE, "Type d'essai", true, new TypeDePlan.Caracteres(false, false, Optional.empty()));
    }

    private static PlanDIntervention.EnteteDuPlan entete() {
        return new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, new IdentifiantUsager(UUID.randomUUID()),
                new PlanDIntervention.Designation(TYPE, "Plan d'essai", Optional.empty()));
    }

    private static PlanDIntervention.Auteur auteur() {
        return new PlanDIntervention.Auteur("inf.tremblay", INSTANT);
    }

    private static EntreeDeRegistre inscription(UUID cle, String section, int numero, Map<String, String> valeurs) {
        return new EntreeDeRegistre(cle, section, numero, VISA, valeurs, Optional.empty());
    }

    private static EntreeDeRegistre constat(int numero, String probleme) {
        return inscription(UUID.randomUUID(), "constats", numero, Map.of("probleme", probleme));
    }

    private static ElementDuPlan objectif(String objectif, List<ca.vinaitsolution.telesoin.domain.plan.Responsable>
            responsables) {
        return new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention("Isolement", Optional.empty(), objectif,
                "Accompagnement"), responsables, new ElementDuPlan.Suivi(Optional.of(JOUR.plusMonths(1)),
                new ElementDuPlan.Resultats(Optional.empty(), Optional.empty()), EtatDeLElement.ACTIF,
                Optional.empty()));
    }

    private PlanDIntervention.Cadre cadre(String gabarit) {
        return new PlanDIntervention.Cadre(type(), Optional.of(gabarits.get(gabarit)));
    }

    private void ouvrir(String gabarit, List<ElementDuPlan> elements, List<EntreeDeRegistre> entrees) {
        refus = catchThrowable(() -> plan = PlanDIntervention.ouvrir(entete(), cadre(gabarit),
                new PlanDIntervention.Contenu(JOUR, null, elements, entrees), auteur()));
    }

    private void reviser(List<EntreeDeRegistre> entrees, String motif) {
        refus = catchThrowable(() -> version = plan.reviser(cadre("pti"), plan.derniere().numero(),
                new PlanDIntervention.Contenu(JOUR.plusDays(14), motif, List.of(), entrees), auteur()));
    }

    private EntreeDeRegistre premierConstat() {
        return plan.derniere().registres().entrees().getFirst();
    }

    @Etantdonné("le gabarit {string} : constats d'évaluation obligatoires et directives infirmières, sans éléments")
    public void gabaritPti(String code) {
        gabarits.put(code, definir(code, Optional.empty(), pti()));
    }

    @Et("le gabarit {string} : une section d'éléments qui exige les responsables et l'échéance")
    public void gabaritPii(String code) {
        gabarits.put(code, definir(code, Optional.empty(), definition(elements(
                champ("problematique", "Besoin", NatureDeChamp.TEXTE, true),
                champ("responsables", "Responsables", NatureDeChamp.TEXTE, true),
                champ("echeance", "Échéance", NatureDeChamp.DATE, true)))));
    }

    @Quand("un plan {string} s'ouvre avec le constat {string} et la directive {string}")
    public void ouvrirAvecConstatEtDirective(String gabarit, String probleme, String directive) {
        ouvrir(gabarit, List.of(), List.of(constat(1, probleme),
                inscription(UUID.randomUUID(), "directives", 1, Map.of("directive", directive))));
    }

    @Quand("un plan {string} s'ouvre avec la seule directive {string}")
    public void ouvrirAvecDirective(String gabarit, String directive) {
        ouvrir(gabarit, List.of(), List.of(inscription(UUID.randomUUID(), "directives", 1,
                Map.of("directive", directive))));
    }

    @Quand("un plan {string} s'ouvre avec un constat sans problème ni besoin")
    public void ouvrirAvecConstatVide(String gabarit) {
        ouvrir(gabarit, List.of(), List.of(inscription(UUID.randomUUID(), "constats", 1, Map.of())));
    }

    @Quand("un plan {string} s'ouvre avec une inscription dans la rubrique {string}")
    public void ouvrirAvecRubriqueInconnue(String gabarit, String rubrique) {
        ouvrir(gabarit, List.of(), List.of(constat(1, "Plaie"), inscription(UUID.randomUUID(), rubrique, 1,
                Map.of())));
    }

    @Quand("un plan {string} s'ouvre avec un constat et un objectif")
    public void ouvrirAvecObjectif(String gabarit) {
        ouvrir(gabarit, List.of(objectif("Cicatrisation", List.of())), List.of(constat(1, "Plaie")));
    }

    @Quand("un plan {string} s'ouvre avec un objectif sans responsable")
    public void ouvrirSansResponsable(String gabarit) {
        ouvrir(gabarit, List.of(objectif("Sortir deux fois par semaine", List.of())), List.of());
    }

    @Alors("le plan est ouvert selon {string} version {int}")
    public void ouvertSelon(String gabarit, int numero) {
        assertThat(refus).isNull();
        assertThat(plan.premiere().registres().gabarit()).contains(new ReferenceDeGabarit(gabarit, numero));
    }

    @Et("le constat {int} et la directive {int} y sont inscrits")
    public void inscrits(int constat, int directive) {
        assertThat(plan.premiere().registres().entrees()).extracting(EntreeDeRegistre::section,
                        EntreeDeRegistre::numero)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("constats", constat),
                        org.assertj.core.groups.Tuple.tuple("directives", directive));
    }

    @Alors("le plan est refusé : {string}")
    public void planRefuse(String extrait) {
        assertThat(refus).isNotNull().hasMessageContaining(extrait);
    }

    @Alors("la révision est refusée : {string}")
    public void revisionRefusee(String extrait) {
        planRefuse(extrait);
    }

    @Alors("l'import est refusé : {string}")
    public void importRefuse(String extrait) {
        planRefuse(extrait);
    }

    @Etantdonné("un plan {string} ouvert avec le constat {string}")
    public void planOuvert(String gabarit, String probleme) {
        ouvrir(gabarit, List.of(), List.of(constat(1, probleme)));
        assertThat(refus).isNull();
    }

    @Quand("le constat {int} est résolu le {word} par {string} et le constat {string} s'ajoute")
    public void resoudre(int numero, String le, String initiales, String probleme) {
        EntreeDeRegistre premier = premierConstat();
        EntreeDeRegistre resolu = new EntreeDeRegistre(premier.cle(), premier.section(), numero,
                premier.inscription(), premier.valeurs(),
                Optional.of(new EntreeDeRegistre.Visa(LocalDate.parse(le), initiales)));
        reviser(List.of(resolu, constat(numero + 1, probleme)), "Réévaluation");
    }

    @Quand("une révision omet le constat 1")
    public void omettre() {
        reviser(List.of(constat(2, "Risque de chute")), "Réévaluation");
    }

    @Quand("une révision change le texte du constat 1 en {string}")
    public void reecrire(String texte) {
        EntreeDeRegistre premier = premierConstat();
        reviser(List.of(inscription(premier.cle(), "constats", 1, Map.of("probleme", texte))), "Réévaluation");
    }

    @Quand("une révision rouvre le constat 1")
    public void rouvrir() {
        List<EntreeDeRegistre> entrees = new ArrayList<>(plan.derniere().registres().entrees());
        EntreeDeRegistre premier = entrees.getFirst();
        entrees.set(0, inscription(premier.cle(), "constats", 1, premier.valeurs()));
        reviser(entrees, "Récidive");
    }

    @Alors("la version {int} est enregistrée")
    public void versionEnregistree(int numero) {
        assertThat(refus).isNull();
        assertThat(version.numero()).isEqualTo(numero);
    }

    @Et("la comparaison des versions {int} et {int} dit {string} pour le constat {int} et {string} pour le constat {int}")
    public void comparaison(int de, int a, String premiere, int premier, String seconde, int second) {
        assertThat(plan.comparer(de, a).inscriptions())
                .extracting(ComparaisonDeVersions.ChangementDInscription::numero,
                        changement -> changement.nature().enClair())
                .containsExactly(org.assertj.core.groups.Tuple.tuple(premier, premiere),
                        org.assertj.core.groups.Tuple.tuple(second, seconde));
    }

    @Quand("l'établissement importe de nouveau le gabarit {string}")
    public void reimporter(String code) {
        importe = definir(code, Optional.of(gabarits.get(code)), pti());
    }

    @Alors("le gabarit {string} est en version {int}")
    public void enVersion(String code, int numero) {
        assertThat(importe.reference()).isEqualTo(new ReferenceDeGabarit(code, numero));
    }

    @Et("la version 1 reste lisible avec ses {int} sections")
    public void premiereLisible(int sections) {
        assertThat(gabarits.get("pti").version()).isEqualTo(1);
        assertThat(gabarits.get("pti").sections()).hasSize(sections);
    }

    @Quand("l'établissement importe un gabarit à deux sections d'éléments")
    public void deuxSectionsDElements() {
        refus = catchThrowable(() -> definir("double", Optional.empty(), definition(elements(),
                new SectionDuGabarit("autres", nom("Autres"), NatureDeSection.ELEMENTS, false, List.of(),
                        Optional.empty()))));
    }

    @Quand("l'établissement importe un gabarit dont la section d'éléments nomme le champ {string}")
    public void champInconnu(String code) {
        refus = catchThrowable(() -> definir("inconnu", Optional.empty(), definition(elements(
                champ(code, code, NatureDeChamp.TEXTE, true)))));
    }

    @Etantdonné("un plan libre ouvert avec l'objectif {string}")
    public void planLibre(String objectif) {
        plan = PlanDIntervention.ouvrir(entete(), type(), new PlanDIntervention.Contenu(JOUR, null,
                List.of(objectif(objectif, List.of()))), auteur());
    }

    @Quand("ce plan est révisé avec un second objectif")
    public void reviserLibre() {
        List<ElementDuPlan> elements = new ArrayList<>(plan.derniere().elements());
        elements.add(objectif("Autonomie", List.of()));
        refus = catchThrowable(() -> version = plan.reviser(type(), 1, new PlanDIntervention.Contenu(JOUR,
                "Ajout", elements), auteur()));
    }

    @Alors("la version {int} est enregistrée sans aucune inscription")
    public void sansInscription(int numero) {
        versionEnregistree(numero);
        assertThat(version.registres().gabarit()).isEmpty();
        assertThat(version.registres().entrees()).isEmpty();
    }
}
