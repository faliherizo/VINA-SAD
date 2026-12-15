package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.PolitiqueDesMotsDePasse;
import ca.vinaitsolution.telesoin.application.usager.AvisALEquipe;
import ca.vinaitsolution.telesoin.application.usager.ConsignerLInaptitude;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.DesignerUnRepresentant;
import ca.vinaitsolution.telesoin.application.usager.SituationsDesUsagers;
import ca.vinaitsolution.telesoin.application.usager.TenirLaRepresentation;
import ca.vinaitsolution.telesoin.application.usager.TraiterLesRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.PolitiqueDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation;
import ca.vinaitsolution.telesoin.application.usager.ActiverLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.ActiverParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.LireLeCompteDuPortail;
import ca.vinaitsolution.telesoin.application.usager.ReinitialiserLeSecondFacteurDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.ReprendreLeCompteParLInvitation;
import ca.vinaitsolution.telesoin.application.usager.SuspendreLeCompteDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.TraiterLaFinDesSuivis;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDeSuspensionApresLeSuivi;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;
import java.util.HashMap;
import java.util.Map;
import ca.vinaitsolution.telesoin.application.usager.OuvrirLeCompteInvite;
import ca.vinaitsolution.telesoin.application.usager.UniteDeLActivation;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite;
import ca.vinaitsolution.telesoin.application.usager.AdresseDActivation;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortailParFinalite;
import ca.vinaitsolution.telesoin.application.usager.RemettreLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import java.util.Optional;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLePortailDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.InviterAuPortail;
import ca.vinaitsolution.telesoin.application.usager.LierUnProche;
import ca.vinaitsolution.telesoin.application.usager.RevoquerLInvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.DureeDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Banc d'essai du portail de l'usager (US-642, ADR-0244) : un établissement, Rita Tremblay inscrite, deux comptes de
 * proches aidants (Marc et Julie Boucher, parents séparés), une infirmière, et les quatre cas d'utilisation branchés sur
 * les mêmes registres en mémoire. L'horloge avance à la demande, pour l'échéance. Partagé par les essais unitaires et
 * les scénarios BDD.
 */
public final class PortailDeLUsagerDEssai {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    public static final Instant DEBUT = Instant.parse("2026-12-12T15:00:00Z");
    /** L'origine publique de l'interface, d'où partent les liens envoyés à distance (US-644). */
    public static final String ORIGINE = "https://telesoin.demonstration.invalid";

    public final AtomicReference<Instant> maintenant = new AtomicReference<>(DEBUT);
    public final Clock horloge = new HorlogeReglable(maintenant);
    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    public final DeclarationsDeConsentementEnMemoire declarations = new DeclarationsDeConsentementEnMemoire();
    public final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    public final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    public final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    public final InvitationsAuPortailDeLUsagerEnMemoire invitations = new InvitationsAuPortailDeLUsagerEnMemoire();
    /** US-645 : le second facteur, les questions de récupération et les suspensions des comptes. */
    public final IdentiteDuCompteEnMemoire.Facteurs facteurs = new IdentiteDuCompteEnMemoire.Facteurs();
    public final IdentiteDuCompteEnMemoire.Questions questions = new IdentiteDuCompteEnMemoire.Questions();
    public final CompteEtFusionEnMemoire.Suspensions suspensions = new CompteEtFusionEnMemoire.Suspensions();
    public final LireLeCompteDuPortail lireLeCompte = new LireLeCompteDuPortail(new LireLeCompteDuPortail.Sources(
            comptes, facteurs, questions, suspensions));
    public final AtomicReference<DureeDeLInvitation> duree = new AtomicReference<>(DureeDeLInvitation.parDefaut());
    public final IdentifiantUsager rita;

    private final AtomicLong compteur = new AtomicLong();
    private final GererLesConsentementsParFinalite finalites = new GererLesConsentementsParFinalite(declarations,
            usagers, referentiels.consultation(), horloge, () -> new UUID(0x642, compteur.incrementAndGet()));

    /** US-644 : le relais de courriel et le fournisseur de textos, en mémoire. */
    public final MessagerieDEssai courriels = new MessagerieDEssai(CanalDeRemise.COURRIEL);
    public final MessagerieDEssai textos = new MessagerieDEssai(CanalDeRemise.TEXTO);
    /** US-644 : l'adresse d'expédition de l'établissement, absente par défaut. */
    public final AtomicReference<String> expediteur = new AtomicReference<>();

    /** US-646 : les inaptitudes, les représentations, la politique de l'établissement et les avis à l'équipe. */
    public final InaptitudesEnMemoire inaptitudes = new InaptitudesEnMemoire();
    public final RepresentationsEnMemoire representations = new RepresentationsEnMemoire();
    public final AtomicReference<PolitiqueDeRepresentation> politique = new AtomicReference<>(
            PolitiqueDeRepresentation.parDefaut());
    public final SituationsDesUsagers situations = new SituationsDesUsagers(inaptitudes,
            etablissement -> politique.get(), etablissement -> horloge);
    public final List<AvisALEquipe.Avis> avis = new ArrayList<>();

    public final RemettreLInvitation remettre = new RemettreLInvitation(List.of(courriels, textos),
            new AdresseDActivation(ORIGINE), etablissement -> Optional.ofNullable(expediteur.get()));
    public final InviterAuPortail inviter = new InviterAuPortail(
            new InviterAuPortail.Sources(invitations, usagers, comptes, referentiels.consultation()),
            new InviterAuPortail.Regles(new ConsentementAuPortailParFinalite(referentiels.consultation(), declarations),
                    etablissement -> duree.get(), alea(), horloge, situations), remettre);
    public final RevoquerLInvitationAuPortail revoquer = new RevoquerLInvitationAuPortail(invitations, horloge);
    public final ConsulterLePortailDeLUsager consulter = new ConsulterLePortailDeLUsager(
            new ConsulterLePortailDeLUsager.Sources(invitations, usagers, consentements, comptes,
                    referentiels.consultation(), lireLeCompte), horloge);
    public final LierUnProche lier = new LierUnProche(
            new LierUnProche.Sources(usagers, comptes, consentements, referentiels.consultation()), horloge);

    /** US-643 : le paramètre « secondFacteurDeLUsager » de l'établissement, « propose » par défaut. */
    public final AtomicBoolean secondFacteurImpose = new AtomicBoolean(false);
    /** US-643 : l'aléa d'où l'activation tire l'identifiant de connexion, qu'un essai peut fixer. */
    public final AtomicReference<AleaDesInvitations> aleaDesIdentifiants = new AtomicReference<>(alea());
    /** US-643 : le journal des authentifications, ligne à ligne. */
    public final List<String> authentifications = new ArrayList<>();

    public final OuvrirLeCompteInvite ouverture = new OuvrirLeCompteInvite(
            new OuvrirLeCompteInvite.Sources(comptes, consentements, invitations, representations),
            new PolitiqueDesMotsDePasse(new ParametresDEssai(horloge).lecture(), EMPREINTES), horloge);
    /** US-645 : la reprise du compte existant par une invitation réémise. */
    public final ReprendreLeCompteParLInvitation reprise = new ReprendreLeCompteParLInvitation(
            new ReprendreLeCompteParLInvitation.Sources(comptes, invitations, facteurs),
            new PolitiqueDesMotsDePasse(new ParametresDEssai(horloge).lecture(), EMPREINTES), horloge);
    public final ActiverLeCompteDuPortail activer = new ActiverLeCompteDuPortail(
            new ActiverLeCompteDuPortail.Sources(invitations, usagers, comptes),
            new ActiverLeCompteDuPortail.Regles(ouverture, reprise, etablissement -> secondFacteurImpose.get(),
                    nombre -> aleaDesIdentifiants.get().octets(nombre), UNITE, journal(authentifications), horloge));

    /** US-649 : l'identité numérique citoyenne — fournisseurs, liaisons et fournisseur simulé — en mémoire. */
    public final IdentiteNumeriqueEnMemoire identiteNumerique = new IdentiteNumeriqueEnMemoire();
    /** US-649 : l'aléa des demandes de fédération, distinct à chaque tirage. */
    private final AtomicLong tirages = new AtomicLong();
    public final ActiverParIdentiteNumerique activerParIdentiteNumerique = new ActiverParIdentiteNumerique(
            new ActiverParIdentiteNumerique.Sources(invitations, usagers, comptes),
            new ActiverParIdentiteNumerique.Federation(identiteNumerique, identiteNumerique.fournisseur(),
                    () -> "etat-%040d".formatted(tirages.incrementAndGet()), identiteNumerique),
            new ActiverParIdentiteNumerique.Regles(ouverture, reprise, etablissement -> secondFacteurImpose.get(),
                    nombre -> aleaDesIdentifiants.get().octets(nombre), UNITE, journal(authentifications), horloge));

    /** US-645 : la réinitialisation du second facteur, après vérification d'identité. */
    public final ReinitialiserLeSecondFacteurDeLUsager reinitialiser = new ReinitialiserLeSecondFacteurDeLUsager(
            new ReinitialiserLeSecondFacteurDeLUsager.Sources(usagers, comptes, facteurs, questions), EMPREINTES,
            horloge);
    /** US-645 : la suspension et sa levée, et le traitement de la fin des suivis sur le suivi de chaque fiche. */
    public final SuspendreLeCompteDeLUsager suspendre = new SuspendreLeCompteDeLUsager(
            new SuspendreLeCompteDeLUsager.Sources(comptes, suspensions, invitations), horloge,
            () -> new UUID(0x645, compteur.incrementAndGet()));
    public final Map<IdentifiantUsager, SuiviDeLaFiche> suivis = new HashMap<>();
    public final AtomicReference<DelaiDeSuspensionApresLeSuivi> delaiApresLeSuivi =
            new AtomicReference<>(DelaiDeSuspensionApresLeSuivi.parDefaut());
    public final TraiterLaFinDesSuivis finDesSuivis = new TraiterLaFinDesSuivis(new TraiterLaFinDesSuivis.Sources(
            comptes, suspensions, (contexte, usager) -> suivis.getOrDefault(usager, SuiviDeLaFiche.jamaisSuivie()),
            etablissement -> delaiApresLeSuivi.get()), suspendre, horloge);

    /** US-646 : la représentation — désignation, tenue, inaptitude, consultation, traitement quotidien. */
    public final DesignerUnRepresentant designer = new DesignerUnRepresentant(new DesignerUnRepresentant.Sources(
            usagers, comptes, consentements, representations, referentiels.consultation()), situations, inviter,
            () -> new UUID(0x646, compteur.incrementAndGet()));
    public final TenirLaRepresentation tenir = new TenirLaRepresentation(new TenirLaRepresentation.Sources(usagers,
            representations, consentements, invitations, referentiels.consultation()), situations);
    public final ConsignerLInaptitude inaptitude = new ConsignerLInaptitude(new ConsignerLInaptitude.Sources(usagers,
            inaptitudes), suspendre, situations, () -> new UUID(0x647, compteur.incrementAndGet()));
    public final ConsulterLaRepresentation consulterLaRepresentation = new ConsulterLaRepresentation(
            new ConsulterLaRepresentation.Sources(usagers, representations, inaptitudes), situations);
    public final TraiterLesRepresentations traiterLesRepresentations = new TraiterLesRepresentations(
            new TraiterLesRepresentations.Sources(representations, usagers, consentements, invitations,
                    referentiels.consultation()), situations, (systeme, un) -> avis.add(un));

    /** Empreinte d'essai d'un mot de passe : lisible, pour qu'un essai voie ce qui a été retenu. */
    public static final EmpreinteMotDePasse EMPREINTES = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String enClair) {
            return "empreinte:" + enClair;
        }

        @Override
        public boolean correspond(String enClair, String empreinte) {
            return ("empreinte:" + enClair).equals(empreinte);
        }
    };

    /** Sans base, l'unité de travail exécute simplement : rien n'est écrit avant que tout soit vérifié. */
    private static final UniteDeLActivation UNITE = new UniteDeLActivation() {
        @Override
        public <T> T executer(Supplier<T> travail) {
            return travail.get();
        }
    };

    private static JournalDesAuthentifications journal(List<String> lignes) {
        return new JournalDesAuthentifications() {
            @Override
            public void refus(IdentifiantEtablissement etablissement, String compte, String motif) {
                lignes.add("refus " + compte + " : " + motif);
            }

            @Override
            public void reussite(IdentifiantEtablissement etablissement, String compte, String voie) {
                lignes.add("réussite " + compte + " : " + voie);
            }

            @Override
            public void compteInconnu(String identifiantSaisi, String voie, String motif) {
                lignes.add("inconnu " + identifiantSaisi + " : " + VoieDuRegistre.admise(voie));
            }

            @Override
            public void verrouillage(IdentifiantEtablissement etablissement, String compte, String motif) {
                lignes.add("verrouillage " + compte);
            }

            @Override
            public void fermeture(IdentifiantEtablissement etablissement, String compte, String cause) {
                lignes.add("fermeture " + compte);
            }
        };
    }

    public PortailDeLUsagerDEssai() {
        rita = inscrire(ICI, "Tremblay", "Rita");
        ouvrirUnCompte("marc.boucher", "Marc Boucher", Role.ROLE_TS_PROCHE, true);
        ouvrirUnCompte("julie.boucher", "Julie Boucher", Role.ROLE_TS_PROCHE, true);
    }

    /** Un aléa cryptographique : les essais n'en lisent jamais la valeur, seulement la forme et l'unicité. */
    private static AleaDesInvitations alea() {
        SecureRandom aleatoire = new SecureRandom();
        return nombre -> {
            byte[] octets = new byte[nombre];
            aleatoire.nextBytes(octets);
            return octets;
        };
    }

    public IdentifiantUsager inscrire(IdentifiantEtablissement etablissement, String nom, String prenom) {
        return inscrire(etablissement, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom, prenom,
                LocalDate.of(1948, 5, 31), null, null));
    }

    /** US-646 : une fiche née ce jour — un mineur, pour le seuil d'âge. */
    public IdentifiantUsager inscrireNeLe(LocalDate naissance, String nom, String prenom) {
        return inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom, prenom, naissance,
                null, null));
    }

    /** US-646 : la valeur du référentiel des qualités de représentant qui porte ce code. */
    public UUID qualite(String code) {
        return referentiels.valeur(ICI, QualiteDeRepresentation.REFERENTIEL, code);
    }

    /** US-644 : une fiche qui porte ce téléphone et ce courriel, l'un ou l'autre pouvant manquer. */
    public IdentifiantUsager inscrireAvecCoordonnees(String telephone, String courriel) {
        return inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay", "Rita",
                LocalDate.of(1948, 5, 31), telephone, courriel));
    }

    private IdentifiantUsager inscrire(IdentifiantEtablissement etablissement, Usager.Identite identite) {
        Usager usager = Usager.inscrire(etablissement, identite, SourceUsager.SAISIE_MANUELLE,
                DEBUT.minus(Duration.ofDays(30)), "agent.inscription");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    public void ouvrirUnCompte(String identifiant, String nom, Role role, boolean actif) {
        CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, identifiant,
                ICI, nom, Set.of(role), "empreinte", false), DEBUT.minus(Duration.ofDays(10)));
        if (!actif) {
            compte.desactiver();
        }
        comptes.avec(compte);
    }

    /** Le compte que l'activation aurait ouvert à l'usager : son identité métier est l'UUID de sa fiche. */
    public void ouvrirLeCompteDeLUsager(IdentifiantUsager usager) {
        comptes.avec(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("u7kq-3mpx-9w", usager.toString(), ICI,
                "Rita Tremblay", Set.of(Role.ROLE_TS_USAGER), "empreinte", false), DEBUT));
    }

    /** L'usager se prononce sur la finalité « portail », devant l'infirmière. */
    public void declarerLePortail(IdentifiantUsager usager, Nature nature) {
        finalites.declarer(personnel(Role.ROLE_TS_INTERVENANT), usager, new GererLesConsentementsParFinalite.Declaration(
                referentiels.valeur(ICI, FinaliteDeConsentement.REFERENTIEL, "PORTAIL"), nature,
                referentiels.valeur(ICI, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, "VERBAL_EN_PERSONNE"),
                nature == Nature.REVOCATION ? null : "PORTAIL v1", null));
    }

    public void avancer(Duration duree) {
        maintenant.updateAndGet(instant -> instant.plus(duree));
    }

    public static ContexteAutorisation personnel(Role role) {
        return new ContexteAutorisation("inf.julie", ICI, Set.of(), EnumSet.of(role));
    }

    public static ContexteAutorisation personnelDAilleurs() {
        return new ContexteAutorisation("inf.gagnon", AILLEURS, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    /** Une horloge qu'un essai fait avancer, pour franchir l'échéance d'une invitation. */
    private static final class HorlogeReglable extends Clock {

        private final AtomicReference<Instant> instant;

        HorlogeReglable(AtomicReference<Instant> instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}
