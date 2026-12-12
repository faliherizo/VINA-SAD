package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite;
import ca.vinaitsolution.telesoin.application.usager.ConsentementAuPortailParFinalite;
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

    public final AtomicReference<Instant> maintenant = new AtomicReference<>(DEBUT);
    public final Clock horloge = new HorlogeReglable(maintenant);
    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    public final DeclarationsDeConsentementEnMemoire declarations = new DeclarationsDeConsentementEnMemoire();
    public final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    public final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    public final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    public final InvitationsAuPortailDeLUsagerEnMemoire invitations = new InvitationsAuPortailDeLUsagerEnMemoire();
    public final AtomicReference<DureeDeLInvitation> duree = new AtomicReference<>(DureeDeLInvitation.parDefaut());
    public final IdentifiantUsager rita;

    private final AtomicLong compteur = new AtomicLong();
    private final GererLesConsentementsParFinalite finalites = new GererLesConsentementsParFinalite(declarations,
            usagers, referentiels.consultation(), horloge, () -> new UUID(0x642, compteur.incrementAndGet()));

    public final InviterAuPortail inviter = new InviterAuPortail(
            new InviterAuPortail.Sources(invitations, usagers, comptes, referentiels.consultation()),
            new InviterAuPortail.Regles(new ConsentementAuPortailParFinalite(referentiels.consultation(), declarations),
                    etablissement -> duree.get(), alea(), horloge));
    public final RevoquerLInvitationAuPortail revoquer = new RevoquerLInvitationAuPortail(invitations, horloge);
    public final ConsulterLePortailDeLUsager consulter = new ConsulterLePortailDeLUsager(
            new ConsulterLePortailDeLUsager.Sources(invitations, usagers, consentements, comptes,
                    referentiels.consultation()), horloge);
    public final LierUnProche lier = new LierUnProche(
            new LierUnProche.Sources(usagers, comptes, consentements, referentiels.consultation()), horloge);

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
        Usager usager = Usager.inscrire(etablissement, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                nom, prenom, LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE,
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
