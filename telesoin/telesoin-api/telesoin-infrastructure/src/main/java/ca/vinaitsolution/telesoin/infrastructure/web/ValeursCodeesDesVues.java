package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes;
import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cohorte.ConsulterCohorte;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite;
import ca.vinaitsolution.telesoin.application.conservation.ConsulterLesArchives;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation;
import ca.vinaitsolution.telesoin.application.demande.OrienterLesDemandes;
import ca.vinaitsolution.telesoin.application.interfacage.GererLesChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.interfacage.SuivreLesInterfaces;
import ca.vinaitsolution.telesoin.application.interfacage.TraiterLesFaitsDICLSC;
import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal;
import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournalDeLExploitation;
import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.application.journal.VerifierLIntegriteDuJournal;
import ca.vinaitsolution.telesoin.application.journal.VerifierLesAncragesDuJournal;
import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans;
import ca.vinaitsolution.telesoin.application.planification.AppliquerLePlanDeRoutes;
import ca.vinaitsolution.telesoin.application.planification.ConsulterMesAvisDAffectation;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite;
import ca.vinaitsolution.telesoin.application.questionnaire.RedigerQuestionnaire;
import ca.vinaitsolution.telesoin.application.rappel.ConsulterMesRappels;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.VuesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.soutien.AgirSousAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.VueAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.usager.GererLaFicheUsager;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.IssueDeLEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLEpuration;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.demande.StatutDOrientation;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EcartDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.MotifDeRupture;
import ca.vinaitsolution.telesoin.domain.libelle.PhraseRedigee;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.plan.ComparaisonDeVersions;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.SituationDeLaVersion;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.Licence;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergiqueDuDossier;
import ca.vinaitsolution.telesoin.domain.sante.StatutConsultation;
import ca.vinaitsolution.telesoin.domain.sante.StatutProbleme;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.SituationDeLAcces;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Les valeurs codées que la couche application rédige en français dans ses vues, et que la frontière web rend dans
 * la langue de la requête (critère 1.2, extension d'ADR-0123).
 *
 * <p>Chaque ligne nomme une vue, la propriété qui porte le <strong>code</strong> stable, celle qui porte le
 * <strong>libellé</strong> français, et l'énumération du code. Les cas d'utilisation restent inchangés : ils ignorent
 * la langue de la requête, et leurs essais lisent toujours le français. Ajouter une vue, c'est ajouter une ligne.
 *
 * <p>La traduction se fait à l'écriture du JSON, par {@link LibellesDesValeurs} — le mécanisme des valeurs exposées,
 * clé {@code valeur.<énumération>.<constante>} —, où que la vue soit imbriquée. Un code absent ou inconnu de
 * l'énumération laisse le libellé français tel quel.
 *
 * <p>Les <strong>phrases composées</strong> de données ({@link PhraseDeVue}) suivent le même chemin : la vue porte
 * le texte français et, à côté, la {@link PhraseRedigee} qui l'a produit; le texte est rendu dans la langue de la
 * requête, et la phrase elle-même n'est pas écrite — le contrat d'API ne change pas.
 */
@Component
public final class ValeursCodeesDesVues extends SimpleModule {

    /** Une valeur codée d'une vue : son code, son libellé, et l'énumération qui donne sens au code. */
    public record ValeurCodee(Class<? extends Record> vue, String code, String libelle,
                              Class<? extends Enum<?>> enumeration, Function<String, Optional<Enum<?>>> resolution) {

        /** Le cas courant : le code est le nom de la constante. */
        public ValeurCodee(Class<? extends Record> vue, String code, String libelle,
                           Class<? extends Enum<?>> enumeration) {
            this(vue, code, libelle, enumeration, nom -> Arrays.stream(enumeration.getEnumConstants())
                    .<Enum<?>>map(constante -> constante).filter(constante -> constante.name().equals(nom))
                    .findFirst());
        }

        Optional<Enum<?>> constante(Object code) {
            return code == null ? Optional.empty()
                    : resolution.apply(code instanceof Enum<?> enumere ? enumere.name() : code.toString());
        }
    }

    /** Une propriété de texte d'une vue, composée par la {@link PhraseRedigee} que porte une propriété voisine. */
    public record PhraseDeVue(Class<? extends Record> vue, String texte, String phrase) {
    }

    static final List<ValeurCodee> VALEURS = List.of(
            // Statuts du dossier de santé et volet allergique.
            new ValeurCodee(VuesDuDossierDeSante.VueProbleme.class, "statut", "statutLibelle", StatutProbleme.class),
            new ValeurCodee(VuesDuDossierDeSante.VueAllergie.class, "statut", "statutLibelle", StatutAllergie.class),
            new ValeurCodee(VuesDuDossierDeSante.VueConsultation.class, "statut", "statutLibelle",
                    StatutConsultation.class),
            new ValeurCodee(VuesDuDossierDeSante.VueStatutAllergique.class, "etat", "libelle",
                    StatutAllergiqueDuDossier.Etat.class),
            // Natures de la chronologie.
            new ValeurCodee(ConsulterLaChronologie.Entree.class, "nature", "natureLibelle",
                    ConsulterLaChronologie.Nature.class),
            // Actes du journal.
            new ValeurCodee(ConsulterLeJournal.VueEntree.class, "acte", "libelleActe", ActeJournalise.class),
            new ValeurCodee(ConsulterLeJournalDeLExploitation.VueActe.class, "acte", "libelleActe",
                    ActeJournalise.class),
            new ValeurCodee(ConsulterUtilisation.LigneActe.class, "acte", "libelle", ActeJournalise.class),
            new ValeurCodee(AgirSousAccesDeSoutien.VueEntree.class, "acte", "libelleActe", ActeJournalise.class),
            // Origines de tâche.
            new ValeurCodee(GererLesTaches.VueTache.class, "origine", "libelleOrigine", OrigineTache.class),
            // Sources de fiche d'usager.
            new ValeurCodee(GererLesUsagers.VueUsager.class, "source", "libelleSource", SourceUsager.class),
            new ValeurCodee(GererLaFicheUsager.VueIdentite.class, "source", "libelleSource", SourceUsager.class),
            // Journal : ruptures de la chaîne et écarts d'ancrage.
            new ValeurCodee(VerifierLIntegriteDuJournal.VueRupture.class, "motif", "libelleMotif",
                    MotifDeRupture.class),
            new ValeurCodee(VerifierLesAncragesDuJournal.VueEcart.class, "motif", "libelle", EcartDAncrage.Motif.class),
            // Portées d'échange externe : le code est celui de la revendication « scope », non le nom de la constante.
            new ValeurCodee(AdministrerLesClientsExternes.VueScope.class, "code", "libelle", ScopeDEchange.class,
                    code -> ScopeDEchange.deCode(code).map(scope -> scope)),
            // Suivis, interfaces, doublons, consentements.
            new ValeurCodee(ConsulterCohorte.LigneCohorte.class, "etat", "libelleEtat", EtatSuivi.class),
            new ValeurCodee(SuivreLesInterfaces.VueMessage.class, "statut", "libelleStatut", StatutDeMessage.class),
            new ValeurCodee(SuivreLesInterfaces.VueTraitement.class, "statut", "libelleStatut",
                    StatutDeMessage.class),
            new ValeurCodee(TraiterLesFaitsDICLSC.VueFait.class, "nature", "libelleNature", FaitRecuDICLSC.Nature.class),
            new ValeurCodee(GererLesChangementsDeSituation.VueChangement.class, "nature", "libelleNature",
                    NatureDeSituation.class),
            new ValeurCodee(GererLesDoublonsDUsagers.VueDoublon.class, "origine", "libelleOrigine",
                    DoublonDUsagers.Origine.class),
            new ValeurCodee(GererLesDoublonsDUsagers.VueDoublon.class, "etat", "libelleEtat",
                    DoublonDUsagers.Etat.class),
            new ValeurCodee(GererLesDoublonsDUsagers.VueDecision.class, "etat", "libelle", DoublonDUsagers.Etat.class),
            new ValeurCodee(GererLesConsentementsParFinalite.VueFinalite.class, "traitement", "traitementEnClair",
                    TraitementSoumisAuConsentement.class),
            // Dossier chronologique, clés, communication.
            new ValeurCodee(ConsulterLeDossierChronologique.VueRubrique.class, "code", "libelle",
                    RubriqueDuDossier.class),
            new ValeurCodee(ConsulterLeDossierChronologique.VueElement.class, "rubrique", "rubriqueLibelle",
                    RubriqueDuDossier.class),
            new ValeurCodee(ConsulterLeDossierChronologique.VueModification.class, "rubrique", "rubriqueLibelle",
                    RubriqueDuDossier.class),
            new ValeurCodee(GererLesCles.VueEvenement.class, "nature", "libelle", NatureDEvenementDeCle.class),
            new ValeurCodee(EchangerDesMessages.VueMessage.class, "roleAuteur", "libelleRoleAuteur",
                    Message.RoleAuteur.class),
            new ValeurCodee(PasserUnAppel.VueAppel.class, "etat", "libelleEtat", EtatAppel.class),
            // Conservation : archives, épurations, calendrier.
            new ValeurCodee(ConsulterLesArchives.VueConservation.class, "lieu", "lieuEnClair", LieuDArchivage.class),
            new ValeurCodee(ConsulterLesArchives.VueArchive.class, "format", "formatEnClair",
                    FormatDuPaquetDArchive.class),
            new ValeurCodee(EpurerSelonLeCalendrier.VueElement.class, "objet", "objetEnClair", ObjetConserve.class),
            new ValeurCodee(EpurerSelonLeCalendrier.VueElement.class, "aLEcheance", "aLEcheanceEnClair",
                    ActionALEcheance.class),
            new ValeurCodee(EpurerSelonLeCalendrier.VueResultat.class, "issue", "issueEnClair",
                    IssueDeLEpuration.class),
            new ValeurCodee(EpurerSelonLeCalendrier.VueEpuration.class, "situation", "situationEnClair",
                    SituationDeLEpuration.class),
            new ValeurCodee(EpurerSelonLeCalendrier.VueResume.class, "situation", "situationEnClair",
                    SituationDeLEpuration.class),
            new ValeurCodee(GererLeCalendrierDeConservation.VueRegle.class, "pointDeDepart", "pointDeDepartEnClair",
                    PointDeDepart.class),
            new ValeurCodee(GererLeCalendrierDeConservation.VueRegle.class, "aLEcheance", "aLEcheanceEnClair",
                    ActionALEcheance.class),
            new ValeurCodee(GererLeCalendrierDeConservation.VueActionALEcheance.class, "code", "libelle",
                    ActionALEcheance.class),
            new ValeurCodee(GererLeCalendrierDeConservation.VuePointDeDepart.class, "code", "libelle",
                    PointDeDepart.class),
            new ValeurCodee(GererLeCalendrierDeConservation.VueCategorie.class, "objet", "objetEnClair",
                    ObjetConserve.class),
            new ValeurCodee(GererLeCalendrierDeConservation.VueReglagesDArchivage.class, "lieu", "lieuEnClair",
                    LieuDArchivage.class),
            // Orientations, synthèses, parc, partenaires.
            new ValeurCodee(OrienterLesDemandes.VueOrientation.class, "statut", "libelleStatut",
                    StatutDOrientation.class),
            new ValeurCodee(VuesDesPartenaires.VueOrientationRecue.class, "statut", "libelleStatut",
                    StatutDOrientation.class),
            new ValeurCodee(VuesDesPartenaires.VueFiche.class, "statut", "libelleStatut", StatutDuPartenaire.class),
            new ValeurCodee(VuesDesPartenaires.VueAvis.class, "nature", "libelle", NatureDAvis.class),
            new ValeurCodee(ConsulterLesSyntheses.VueSynthese.class, "niveau", "niveauLibelle",
                    NiveauDePreoccupation.class),
            new ValeurCodee(ConsulterLesSyntheses.VueExtrait.class, "niveau", "niveauLibelle",
                    NiveauDePreoccupation.class),
            new ValeurCodee(GererLeParc.LigneParc.class, "famille", "libelleFamille", FamilleAppareil.class),
            new ValeurCodee(GererLeParc.LigneParc.class, "etat", "libelleEtat", EtatAppareil.class),
            // Plans d'intervention et gabarits.
            new ValeurCodee(VuesDesPlans.VueResponsable.class, "nature", "natureEnClair", Responsable.Nature.class),
            new ValeurCodee(VuesDesPlans.VueSuivi.class, "etat", "etatEnClair", EtatDeLElement.class),
            new ValeurCodee(VuesDesPlans.VueVersionResumee.class, "situation", "situationEnClair",
                    SituationDeLaVersion.class),
            new ValeurCodee(VuesDesPlans.VueChangement.class, "nature", "natureEnClair",
                    ComparaisonDeVersions.Nature.class),
            new ValeurCodee(VuesDesGabarits.VueChangementDInscription.class, "nature", "natureEnClair",
                    ComparaisonDeVersions.NatureDInscription.class),
            // Routes, continuité.
            new ValeurCodee(AppliquerLePlanDeRoutes.VueMaintien.class, "raison", "enClair",
                    ApplicationDuPlan.RaisonDeMaintien.class),
            new ValeurCodee(ConsulterMesAvisDAffectation.VueAvis.class, "nature", "natureEnClair",
                    AvisDAffectation.Nature.class),
            new ValeurCodee(PlanifierLesRoutes.VueNonAffectee.class, "raison", "enClair",
                    RaisonDeNonAffectation.class),
            new ValeurCodee(SuivreLaRouteExecutee.VueEtapeExecutee.class, "ponctualite", "enClair",
                    RouteExecutee.Ponctualite.class),
            new ValeurCodee(VuesDeLaContinuite.VueElement.class, "nature", "libelleNature", NatureDeCharge.class),
            // Questionnaires, rappels, soutien.
            new ValeurCodee(RedigerQuestionnaire.VueProvenance.class, "licence", "libelleLicence", Licence.class),
            new ValeurCodee(ConsulterMesRappels.VueRappel.class, "parametre", "libelle", Parametre.class),
            new ValeurCodee(VueAccesDeSoutien.VuePortee.class, "code", "libelle", PorteeDuSoutien.class),
            new ValeurCodee(VueAccesDeSoutien.VueActe.class, "portee", "libelle", PorteeDuSoutien.class),
            new ValeurCodee(VueAccesDeSoutien.class, "situation", "situationEnClair", SituationDeLAcces.class));

    static final List<PhraseDeVue> PHRASES = List.of(
            // Titres « Résolution — … », « Début — … », « Arrêt — … » de la chronologie du dossier de santé.
            new PhraseDeVue(ConsulterLaChronologie.Entree.class, "titre", "titreRedige"));

    /** Le constructeur que Spring retient : l'autre, à trois arguments, ne sert qu'aux essais. */
    @Autowired
    public ValeursCodeesDesVues(LibellesDesValeurs libelles) {
        this(libelles, VALEURS, PHRASES);
    }

    ValeursCodeesDesVues(LibellesDesValeurs libelles, List<ValeurCodee> valeurs, List<PhraseDeVue> phrases) {
        super("ValeursCodeesDesVues");
        setSerializerModifier(new Traduction(libelles, valeurs, phrases));
    }

    static final class Traduction extends BeanSerializerModifier {

        private final transient LibellesDesValeurs libelles;
        private final transient List<ValeurCodee> valeurs;
        private final transient List<PhraseDeVue> phrases;

        Traduction(LibellesDesValeurs libelles, List<ValeurCodee> valeurs, List<PhraseDeVue> phrases) {
            this.libelles = libelles;
            this.valeurs = valeurs;
            this.phrases = phrases;
        }

        @Override
        public List<BeanPropertyWriter> changeProperties(SerializationConfig configuration, BeanDescription vue,
                                                         List<BeanPropertyWriter> proprietes) {
            valeurs.stream().filter(valeur -> valeur.vue().equals(vue.getBeanClass()))
                    .forEach(valeur -> traduire(valeur, proprietes));
            phrases.stream().filter(phrase -> phrase.vue().equals(vue.getBeanClass()))
                    .forEach(phrase -> rediger(phrase, proprietes));
            return proprietes;
        }

        private void traduire(ValeurCodee valeur, List<BeanPropertyWriter> proprietes) {
            Optional<BeanPropertyWriter> code = nommee(proprietes, valeur.code());
            Optional<BeanPropertyWriter> libelle = nommee(proprietes, valeur.libelle());
            if (code.isEmpty() || libelle.isEmpty()) {
                return;
            }
            proprietes.set(proprietes.indexOf(libelle.get()),
                    new LibelleTraduit(libelle.get(), code.get(), valeur, libelles));
        }

        private void rediger(PhraseDeVue phrase, List<BeanPropertyWriter> proprietes) {
            Optional<BeanPropertyWriter> texte = nommee(proprietes, phrase.texte());
            Optional<BeanPropertyWriter> redigee = nommee(proprietes, phrase.phrase());
            if (texte.isEmpty() || redigee.isEmpty()) {
                return;
            }
            proprietes.set(proprietes.indexOf(texte.get()), new PhraseTraduite(texte.get(), redigee.get(), libelles));
            proprietes.remove(redigee.get());
        }

        private static Optional<BeanPropertyWriter> nommee(List<BeanPropertyWriter> proprietes, String nom) {
            return proprietes.stream().filter(propriete -> propriete.getName().equals(nom)).findFirst();
        }
    }

    /** Le libellé français d'une vue, rendu dans la langue de la requête d'après le code voisin. */
    static final class LibelleTraduit extends BeanPropertyWriter {

        private static final long serialVersionUID = 1L;

        private final transient BeanPropertyWriter code;
        private final transient ValeurCodee valeur;
        private final transient LibellesDesValeurs libelles;

        LibelleTraduit(BeanPropertyWriter libelle, BeanPropertyWriter code, ValeurCodee valeur,
                       LibellesDesValeurs libelles) {
            super(libelle);
            this.code = code;
            this.valeur = valeur;
            this.libelles = libelles;
        }

        @Override
        public void serializeAsField(Object vue, JsonGenerator generateur, SerializerProvider fournisseur)
                throws Exception {
            Optional<Enum<?>> constante = valeur.constante(code.get(vue));
            if (!(get(vue) instanceof String francais) || constante.isEmpty()) {
                super.serializeAsField(vue, generateur, fournisseur);
                return;
            }
            generateur.writeFieldName(_name);
            generateur.writeString(libelles.libelle(constante.get(), francais));
        }
    }

    /** Le texte français d'une vue, rendu dans la langue de la requête d'après la phrase voisine qui l'a composé. */
    static final class PhraseTraduite extends BeanPropertyWriter {

        private static final long serialVersionUID = 1L;

        private final transient BeanPropertyWriter phrase;
        private final transient LibellesDesValeurs libelles;

        PhraseTraduite(BeanPropertyWriter texte, BeanPropertyWriter phrase, LibellesDesValeurs libelles) {
            super(texte);
            this.phrase = phrase;
            this.libelles = libelles;
        }

        @Override
        public void serializeAsField(Object vue, JsonGenerator generateur, SerializerProvider fournisseur)
                throws Exception {
            if (!(phrase.get(vue) instanceof PhraseRedigee redigee)) {
                super.serializeAsField(vue, generateur, fournisseur);
                return;
            }
            generateur.writeFieldName(_name);
            generateur.writeString(libelles.phrase(redigee));
        }
    }
}
