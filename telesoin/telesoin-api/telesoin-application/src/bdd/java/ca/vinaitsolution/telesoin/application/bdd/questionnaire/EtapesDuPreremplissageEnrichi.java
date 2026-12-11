package ca.vinaitsolution.telesoin.application.bdd.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlansDInterventionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteeHorsEquipeDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.intervention.SourcesDeLaDerniereNote;
import ca.vinaitsolution.telesoin.application.plan.SourcesDuPlanEnVigueur;
import ca.vinaitsolution.telesoin.application.questionnaire.CatalogueDesSourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheUsager;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;
import ca.vinaitsolution.telesoin.application.questionnaire.StructurerUnFormulaire;
import ca.vinaitsolution.telesoin.application.usager.MilieuxDeVieEnVigueurDeLaFiche;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDeLaFicheSad;
import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuMilieuDeVie;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/** Étapes de « Préremplissage enrichi des formulaires » (US-614, CE-01 à CE-08). */
public class EtapesDuPreremplissageEnrichi {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT, FUSEAU);
    private static final ContexteAutorisation INF_ROY = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final ContexteAutorisation SANS_ACCES = new ContexteAutorisation("inf.gagnon", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT), Set.of("questionnaires.formulaires.remplir"));
    private static final ContexteAutorisation PILOTAGE = new ContexteAutorisation("pilote.clinique", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private static final UUID PINS = UUID.fromString("00000000-0000-4000-8000-000000000614");
    private static final Responsable INFIRMIERE = Responsable.intervenant("inf.roy", "Julie Roy");

    /** Champ du formulaire → source qu'il nomme. */
    private static final Map<String, String> CHAMPS = champs();

    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final FicheUsagerEnMemoire.Historique historique = new FicheUsagerEnMemoire.Historique();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(usagers, historique);
    private final FicheUsagerEnMemoire.MilieuxDeVie milieux = new FicheUsagerEnMemoire.MilieuxDeVie();
    private final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    private final DepotsEnMemoire.Interventions notes = new DepotsEnMemoire.Interventions();
    private final PorteeHorsEquipeDEssai portee = new PorteeHorsEquipeDEssai();
    private final DepotsEnMemoire.Questionnaires formulaires = new DepotsEnMemoire.Questionnaires();
    private final FormulairesEnrichisEnMemoire.Saisies saisies = new FormulairesEnrichisEnMemoire.Saisies();
    private final CatalogueDesSourcesDuDossier catalogue = new CatalogueDesSourcesDuDossier(List.of(
            new SourcesDeLaFicheUsager(usagers),
            new SourcesDeLaFicheSad(fiches, historique, referentiels.consultation()),
            new SourcesDuMilieuDeVie(new MilieuxDeVieEnVigueurDeLaFiche(milieux, new Repertoire(),
                    referentiels.consultation()), CALENDRIER),
            new SourcesDuPlanEnVigueur(plans, portee, CALENDRIER),
            new SourcesDeLaDerniereNote(notes, portee, CALENDRIER)));
    private final AtomicLong compteur = new AtomicLong();
    private final SaisirUnFormulaire saisir = new SaisirUnFormulaire(new SaisirUnFormulaire.Ports(formulaires, saisies,
            usagers, catalogue, (contexte, usager, contexteDIntervention) -> SituationDeSaisie.inconnue(), CALENDRIER),
            () -> new UUID(0x614, compteur.incrementAndGet()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private IdentifiantUsager rita;
    private SaisieEnCours saisie;
    private List<SourcesDuDossier.SourceDeclaree> offertes = List.of();

    /** Le répertoire des partenaires vu par le port des milieux de vie : la seule Résidence des Pins. */
    private static final class Repertoire implements RessourcesDesMilieuxDeVie {

        private static final RessourceDuMilieuDeVie RESIDENCE = new RessourceDuMilieuDeVie(PINS, "Résidence des Pins",
                Optional.of("300, boulevard de Gaspé, Gaspé"));

        @Override
        public List<RessourceDuMilieuDeVie> proposees(ContexteAutorisation contexte) {
            return List.of(RESIDENCE);
        }

        @Override
        public Optional<RessourceDuMilieuDeVie> ressource(ContexteAutorisation contexte, UUID identifiant) {
            return Optional.of(RESIDENCE).filter(ressource -> ressource.identifiant().equals(identifiant));
        }
    }

    private static Map<String, String> champs() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("PRENOM", SourcesDeLaFicheUsager.PRENOM);
        champs.put("NAM", SourcesDeLaFicheUsager.NAM);
        champs.put("LANGUE", SourcesDeLaFicheSad.LANGUE);
        champs.put("LIEU", SourcesDeLaFicheSad.LIEU_DE_PRESTATION);
        champs.put("PERSONNES", SourcesDeLaFicheSad.PERSONNES_RESSOURCES);
        champs.put("MILIEU", SourcesDuMilieuDeVie.MILIEU_DE_VIE);
        champs.put("ADRESSE-MILIEU", SourcesDuMilieuDeVie.ADRESSE_DU_MILIEU);
        champs.put("PROBLEMATIQUES", SourcesDuPlanEnVigueur.PROBLEMATIQUES);
        champs.put("OBJECTIFS", SourcesDuPlanEnVigueur.OBJECTIFS);
        champs.put("NOTE", SourcesDeLaDerniereNote.DERNIERE_NOTE);
        champs.put("JOUR-NOTE", SourcesDeLaDerniereNote.JOUR_DE_LA_DERNIERE_NOTE);
        return champs;
    }

    private static Instant le(String jour) {
        return LocalDate.parse(jour).atTime(10, 0).atZone(FUSEAU).toInstant();
    }

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(referentiels.valeur(ICI, type, code));
    }

    @Etantdonné("l'usagère Rita Tremblay inscrite à l'établissement")
    public void usagere() {
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                "Tremblay", "Rita", LocalDate.of(1948, 5, 31), "418-555-0101", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT.minus(Duration.ofDays(400)), "agent");
        usagers.enregistrer(inscrite);
        rita = inscrite.identifiant();
    }

    @Etantdonné("le formulaire {string} dont chaque champ nomme une source du dossier")
    public void formulaire(String code) {
        List<Question> questions = new ArrayList<>();
        CHAMPS.forEach((champ, source) -> questions.add(new Question(champ, champ, null,
                champ.equals("JOUR-NOTE") ? TypeQuestion.DATE : TypeQuestion.TEXTE, List.of(), false, null,
                ProprietesDuChamp.depuis(null, null, null, source))));
        formulaires.versions.add(new VersionQuestionnaire(code, 1, "Évaluation SAD", questions, List.of(),
                Instant.EPOCH, Destination.INTERVENANT));
    }

    @Etantdonné("la fiche SAD de Rita révisée le {string} en français, avec son domicile lieu de prestation et Paul "
            + "Tremblay pour personne-ressource")
    public void ficheSad(String jour) {
        ContenuDeLaFiche contenu = new ContenuDeLaFiche(Optional.empty(),
                Optional.of(valeur(ReferentielsDeLaFiche.LANGUE, "FR")), Optional.empty(),
                List.of(new AdresseDeLUsager(valeur(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "POSTALE"), "C.P. 45",
                                Optional.empty(), "Gaspé", Optional.empty(), Optional.empty(), false, Optional.empty()),
                        new AdresseDeLUsager(valeur(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "DOMICILE"),
                                "12, rue des Érables", Optional.empty(), "Gaspé", Optional.of("QC"),
                                Optional.of("G4X 1A1"), true, Optional.of("Entrée par l'arrière"))),
                List.of(new PersonneRessource("Paul Tremblay", valeur(ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, "ENFANT"),
                        valeur(ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, "PROCHE_AIDANT"),
                        Optional.of("418-555-0199"), Optional.empty())),
                List.of());
        fiches.enregistrer(FicheUsager.vierge(rita, ICI).reviser(0, contenu, id -> id.valeur().toString(), "agent",
                le(jour)).orElseThrow());
    }

    @Etantdonné("Rita vit en {string} à la {string} depuis le {string}")
    public void vitEnRessource(String type, String ressource, String depuis) {
        assertThat(ressource).isEqualTo("Résidence des Pins");
        declarerMilieu(type, Optional.of(PINS), "300, boulevard de Gaspé, Gaspé", depuis);
    }

    @Et("Rita déménage en {string} le {string}")
    public void demenage(String type, String depuis) {
        declarerMilieu(type, Optional.empty(), "1, rue du CHSLD, Gaspé", depuis);
    }

    private void declarerMilieu(String type, Optional<UUID> ressource, String adresse, String depuis) {
        milieux.declarer(new MilieuDeVie(UUID.randomUUID(), rita, ICI,
                new MilieuDeVie.Lieu(valeur(ReferentielsDeLaFiche.MILIEU_DE_VIE, type), ressource, Optional.empty(),
                        adresse), LocalDate.parse(depuis), new MilieuDeVie.Declaration("agent", MAINTENANT)));
    }

    @Etantdonné("le PII de Rita en vigueur depuis le {string} avec {string} actif et {string} atteinte")
    public void plan(String depuis, String active, String atteinte) {
        plans.ouvrir(PlanDIntervention.reconstituer(new PlanDIntervention.EnteteDuPlan(UUID.randomUUID(), ICI, rita,
                new PlanDIntervention.Designation(new IdentifiantValeur(UUID.randomUUID()), "PII", null)),
                new ArrayList<>(List.of(new VersionDuPlan(1, new VersionDuPlan.Enregistrement(LocalDate.parse(depuis),
                        "inf.roy", le(depuis)), Optional.empty(), List.of(
                                element(active, "Se déplacer sans chute", EtatDeLElement.ACTIF),
                                element(atteinte, "Cicatrisation", EtatDeLElement.ATTEINT)))))));
    }

    @Et("une révision du PII à venir le {string}")
    public void revisionAVenir(String jour) {
        PlanDIntervention pii = plans.deLUsager(ICI, rita).getFirst();
        List<VersionDuPlan> versions = new ArrayList<>(pii.versions());
        versions.add(new VersionDuPlan(2, new VersionDuPlan.Enregistrement(LocalDate.parse(jour), "inf.roy",
                MAINTENANT), Optional.of("Révision prévue"), List.of(element("Isolement", "Sortir chaque semaine",
                EtatDeLElement.ACTIF))));
        plans.ajouterVersion(PlanDIntervention.reconstituer(pii.entete(), versions), versions.getLast());
    }

    private static ElementDuPlan element(String problematique, String objectif, EtatDeLElement etat) {
        return new ElementDuPlan(UUID.randomUUID(), new ElementDuPlan.Intention(problematique, Optional.empty(),
                objectif, "Visites hebdomadaires"), List.of(INFIRMIERE), new ElementDuPlan.Suivi(Optional.empty(),
                new ElementDuPlan.Resultats(Optional.empty(),
                        Optional.ofNullable(etat == EtatDeLElement.ATTEINT ? "Plaie refermée" : null)),
                etat, Optional.empty()));
    }

    @Etantdonné("une note d'intervention du {string} : {string}")
    public void note(String jour, String resume) {
        consigner(resume, le(jour), null);
    }

    @Etantdonné("une note d'intervention du {string} : {string} rectifiée en {string}")
    public void noteRectifiee(String jour, String resume, String rectifie) {
        NoteIntervention originale = consigner(resume, le(jour), null);
        consigner(rectifie, le(jour), originale.identifiant());
    }

    @Etantdonné("une note d'intervention du {string} de {int} caractères")
    public void noteLongue(String jour, int longueur) {
        consigner("n".repeat(longueur), le(jour), null);
    }

    private NoteIntervention consigner(String resume, Instant realiseeA, UUID rectifiee) {
        NoteIntervention note = new NoteIntervention(UUID.randomUUID(), rita, ICI,
                new IdentifiantValeur(UUID.randomUUID()), resume, Duration.ofMinutes(30), null, rectifiee,
                rectifiee == null ? null : "Coquille", "inf.roy", realiseeA,
                realiseeA.plus(Duration.ofMinutes(rectifiee == null ? 10 : 20)));
        notes.consigner(note);
        return note;
    }

    @Et("Rita est suivie par une équipe dont inf.roy n'est pas membre")
    public void horsDeLaPortee() {
        portee.horsDeLaPortee.add(rita);
    }

    @Quand("inf.roy ouvre le formulaire {string} pour Rita")
    public void ouvrir(String code) {
        ouvrirEn(INF_ROY, code);
    }

    @Quand("une intervenante sans accès aux plans ni au dossier ouvre le formulaire {string} pour Rita")
    public void ouvrirSansAcces(String code) {
        ouvrirEn(SANS_ACCES, code);
    }

    private void ouvrirEn(ContexteAutorisation contexte, String code) {
        saisie = saisir.ouvrir(contexte, rita, new SaisirUnFormulaire.Ouverture(rita, code, null)).saisie();
    }

    @Et("inf.roy enregistre la saisie sans y toucher")
    public void enregistrerSansToucher() {
        saisir.enregistrer(INF_ROY, rita, saisie.identifiant(), saisie.reponses());
        saisie = saisir.reprendre(INF_ROY, rita, saisie.identifiant()).saisie();
    }

    @Quand("le pilotage consulte les sources offertes au concepteur")
    public void consulterLesSources() {
        offertes = new StructurerUnFormulaire(new DepotsEnMemoire.RedactionQuestionnaires(), catalogue, CALENDRIER,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC)).sources(PILOTAGE);
    }

    @Alors("le champ {string} vaut {string}")
    public void champ(String champ, String valeur) {
        assertThat(saisie.reponses()).containsEntry(champ, valeur);
    }

    @Alors("la provenance du champ {string} est {string} datée du {string}")
    public void provenance(String champ, String source, String jour) {
        OrigineDuPreremplissage origine = saisie.origines().get(champ);
        assertThat(origine.source()).isEqualTo(source);
        assertThat(origine.dateDeLaDonnee().atZone(FUSEAU).toLocalDate()).isEqualTo(LocalDate.parse(jour));
    }

    @Alors("les champs {string}, {string} et {string} restent vides")
    public void vides(String premier, String deuxieme, String troisieme) {
        assertThat(saisie.reponses()).doesNotContainKeys(premier, deuxieme, troisieme);
        assertThat(saisie.origines()).doesNotContainKeys(premier, deuxieme, troisieme);
    }

    @Alors("le champ {string} tient en {int} caractères et se termine par {string}")
    public void coupe(String champ, int longueur, String fin) {
        assertThat(saisie.reponses().get(champ)).hasSizeLessThanOrEqualTo(longueur).endsWith(fin);
    }

    @Et("la provenance du champ {string} tient toujours")
    public void provenanceTient(String champ) {
        assertThat(saisie.origines()).containsKey(champ);
        assertThat(saisie.origines().get(champ).valeurLue()).isEqualTo(saisie.reponses().get(champ));
    }

    @Alors("le catalogue offre les sources :")
    public void catalogueOffre(DataTable attendues) {
        Map<String, TypeQuestion> parCode = new LinkedHashMap<>();
        offertes.forEach(source -> parCode.put(source.code(), source.typeConseille()));
        attendues.asLists().forEach(ligne -> assertThat(parCode)
                .containsEntry(ligne.get(0).strip(), TypeQuestion.valueOf(ligne.get(1).strip())));
        assertThat(offertes).allSatisfy(source -> assertThat(source.libelle()).isNotBlank());
    }
}
