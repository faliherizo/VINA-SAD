package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.exercice.ReglesDeConsignation;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SituationsDeSaisie;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Banc d'essai de la consignation par champ d'exercice (US-421, ADR-0039) : un établissement, une
 * usagère suivie, une infirmière, une travailleuse sociale, l'administration, et les cas d'utilisation
 * branchés sur les mêmes registres en mémoire. Partagé par les essais unitaires et les scénarios BDD.
 */
public final class ConsignationDEssai {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final Instant MAINTENANT = Instant.parse("2026-11-19T12:00:00Z");
    public static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    public static final String GRILLE = "GRILLE-CHUTE";

    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    public final DepotsEnMemoire.Interventions interventions = new DepotsEnMemoire.Interventions();
    public final DepotsEnMemoire.Episodes episodes = new DepotsEnMemoire.Episodes();
    public final DepotsEnMemoire.Questionnaires formulaires = new DepotsEnMemoire.Questionnaires();
    public final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    public final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    public final ConsignationEnMemoire.Regles regles = new ConsignationEnMemoire.Regles();
    public final ConsignationEnMemoire.Champs champs = new ConsignationEnMemoire.Champs();
    public final ConsignationEnMemoire.Corrections corrections = new ConsignationEnMemoire.Corrections();
    public final ReglesDeConsignation consignation = ReglesDeConsignation.depuis(regles, champs);

    public final AdministrerLaConsignation administrer = new AdministrerLaConsignation(
            new AdministrerLaConsignation.Ports(regles, champs, comptes), referentiels.consultation(), HORLOGE);
    public final DocumenterUneIntervention documenter = new DocumenterUneIntervention(
            new DocumenterUneIntervention.Sources(interventions, episodes, referentiels.consultation()),
            new DocumenterUneIntervention.Regles(consignation, etablissement -> Duration.ofHours(24)),
            PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), HORLOGE);
    public final RemplirUnFormulaire remplir = new RemplirUnFormulaire(
            new RemplirUnFormulaire.Sources(formulaires, usagers, SituationsDeSaisie.INCONNUE, etablissement -> HORLOGE),
            new RemplirUnFormulaire.Consignation(consignation, corrections), HORLOGE);

    public final Usager rita = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
            "Tremblay", "Rita", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE,
            MAINTENANT.minus(Duration.ofDays(30)), "inscription");

    public final ContexteAutorisation administration = contexte("admin.essai", Role.ROLE_TS_ADMINISTRATION);
    public final ContexteAutorisation infirmiere = contexte("inf.essai", Role.ROLE_TS_INTERVENANT);
    public final ContexteAutorisation travailleuseSociale = contexte("ts.essai", Role.ROLE_TS_INTERVENANT);

    public ConsignationDEssai() {
        usagers.enregistrer(rita);
        episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(rita.identifiant(), ICI, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
        for (String compte : List.of("inf.essai", "ts.essai")) {
            comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(compte, compte, ICI, compte,
                    Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), MAINTENANT));
        }
        formulaires.versions.add(new VersionQuestionnaire(GRILLE, 1, "Grille de risque de chute",
                List.of(Question.ouiNon("CHUTE", "Chute depuis la dernière visite?", true)), List.of(),
                Instant.EPOCH, Destination.INTERVENANT));
    }

    private static ContexteAutorisation contexte(String qui, Role role) {
        return new ContexteAutorisation(qui, ICI, Set.of(), EnumSet.of(role));
    }

    public UUID profession(String code) {
        return referentiels.valeur(ICI, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, code);
    }

    public UUID typeDeNote(String code) {
        return referentiels.typeDIntervention(ICI, code);
    }

    /** L'infirmière détient « INFIRMIERE », la travailleuse sociale « TRAVAILLEUR_SOCIAL ». */
    public ConsignationDEssai avecLesChampsAttribues() {
        administrer.attribuer(administration, "inf.essai", profession("INFIRMIERE"));
        administrer.attribuer(administration, "ts.essai", profession("TRAVAILLEUR_SOCIAL"));
        return this;
    }

    public void reserverLeType(String code, String champ, boolean motifExige) {
        administrer.definir(administration, new AdministrerLaConsignation.Definition(NatureDeConsignation.TYPE_DE_NOTE,
                typeDeNote(code).toString(), champ == null ? Set.of() : Set.of(profession(champ)), motifExige));
    }

    public void reserverLeFormulaire(String code, String champ, boolean motifExige) {
        administrer.definir(administration, new AdministrerLaConsignation.Definition(
                NatureDeConsignation.FICHE_DE_FORMULAIRE, code, Set.of(profession(champ)), motifExige));
    }

    public String consigner(ContexteAutorisation qui, String type, Instant realiseeA) {
        return documenter.consigner(qui, new DocumenterUneIntervention.CommandeNote(rita.identifiant(),
                typeDeNote(type), "Appel de suivi : saturation stable.", 15, null, realiseeA));
    }
}
