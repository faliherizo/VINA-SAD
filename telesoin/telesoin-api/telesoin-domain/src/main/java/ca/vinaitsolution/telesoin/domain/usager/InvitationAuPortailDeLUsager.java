package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * L'invitation au portail (US-642, ADR-0244) : le seul chemin par lequel s'ouvrira le compte d'un usager, ou celui d'un
 * proche aidant qu'il désigne. Émise par un geste du personnel, à usage unique, échue après la durée que l'établissement
 * retient, révocable. Elle ne porte que les empreintes de ses deux secrets — le jeton du lien et le code de remise —,
 * rendus en clair une seule fois, à l'émission ({@link InvitationEmise}).
 */
public final class InvitationAuPortailDeLUsager {

    private final UUID identifiant;
    private final Destination destination;
    private final Secrets secrets;
    private final Instant emiseA;
    private final Instant echeance;
    private final String emisePar;
    private Instant revoqueeA;
    private String revoqueePar;
    private Instant consommeeA;

    /** À qui va l'invitation : la fiche de l'usager, dans son établissement, et le proche s'il s'agit d'un proche. */
    public record Destination(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                              Optional<ProcheInvite> proche) {

        public Destination {
            if (usager == null || etablissement == null || proche == null) {
                throw new RegleMetierViolee("refus.domaine.usager.invitation-sans-destination",
                        "Une invitation au portail porte sa fiche et son établissement.");
            }
        }

        public NatureDInvitation nature() {
            return proche.isPresent() ? NatureDInvitation.PROCHE : NatureDInvitation.USAGER;
        }
    }

    /** Les empreintes du jeton et du code de remise, seules conservées. */
    public record Secrets(EmpreinteDeSecret jeton, EmpreinteDeSecret code) {

        public Secrets {
            Objects.requireNonNull(jeton);
            Objects.requireNonNull(code);
        }
    }

    /** Ce que la persistance rend du cycle de vie : émission, échéance, révocation, consommation. */
    public record Cycle(Instant emiseA, Instant echeance, String emisePar, Instant revoqueeA, String revoqueePar,
                        Instant consommeeA) {
    }

    private InvitationAuPortailDeLUsager(UUID identifiant, Destination destination, Secrets secrets, Cycle cycle) {
        this.identifiant = Objects.requireNonNull(identifiant);
        this.destination = Objects.requireNonNull(destination);
        this.secrets = Objects.requireNonNull(secrets);
        if (cycle.emisePar() == null || cycle.emisePar().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.usager.invitation-sans-auteur",
                    "La personne qui émet une invitation au portail doit être identifiée.");
        }
        this.emiseA = Objects.requireNonNull(cycle.emiseA());
        this.echeance = Objects.requireNonNull(cycle.echeance());
        this.emisePar = cycle.emisePar();
        this.revoqueeA = cycle.revoqueeA();
        this.revoqueePar = cycle.revoqueePar();
        this.consommeeA = cycle.consommeeA();
    }

    /**
     * Émet une invitation : identifiant, jeton et code tirés de l'aléa, échéance au bout de la durée retenue.
     *
     * @return l'invitation et ses deux secrets en clair, à remettre maintenant ou jamais
     */
    public static InvitationEmise emettre(Destination destination, Emission emission, AleaDesInvitations alea) {
        UUID identifiant = identifiantTire(alea);
        JetonDInvitation jeton = JetonDInvitation.tirer(alea);
        CodeDeRemise code = CodeDeRemise.tirer(alea);
        Instant maintenant = emission.maintenant();
        InvitationAuPortailDeLUsager invitation = new InvitationAuPortailDeLUsager(identifiant, destination,
                new Secrets(jeton.empreinte(), code.empreinte(identifiant)),
                new Cycle(maintenant, maintenant.plus(emission.duree().duree()), emission.par(), null, null, null));
        return new InvitationEmise(invitation, jeton, code);
    }

    /** Qui émet, quand, et pour combien de temps. */
    public record Emission(String par, Instant maintenant, DureeDeLInvitation duree) {

        public Emission {
            Objects.requireNonNull(maintenant);
            Objects.requireNonNull(duree);
        }
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static InvitationAuPortailDeLUsager reconstituer(UUID identifiant, Destination destination, Secrets secrets,
                                                  Cycle cycle) {
        return new InvitationAuPortailDeLUsager(identifiant, destination, secrets, cycle);
    }

    /**
     * Refuse une invitation de l'usager s'il en a déjà une active : un seul lien vaut à la fois, sans quoi un lien
     * oublié dans une boîte partagée resterait une porte ouverte. Les invitations de proches ne comptent pas.
     */
    public static void exigerAucuneInvitationActiveDeLUsager(Collection<InvitationAuPortailDeLUsager> deLaFiche,
                                                             Instant maintenant) {
        boolean dejaActive = deLaFiche.stream().anyMatch(invitation ->
                invitation.nature() == NatureDInvitation.USAGER && invitation.etatA(maintenant) == EtatDeLInvitation.ACTIVE);
        if (dejaActive) {
            throw new InvitationDejaActive();
        }
    }

    /** Révoque l'invitation : son lien et son code ne valent plus rien. Une invitation close ne se révoque pas. */
    public void revoquer(String par, Instant maintenant) {
        if (etatA(maintenant) != EtatDeLInvitation.ACTIVE) {
            throw new InvitationNonActive();
        }
        revoqueeA = maintenant;
        revoqueePar = par;
    }

    /** L'état à cet instant : la révocation et la consommation priment l'échéance. */
    public EtatDeLInvitation etatA(Instant instant) {
        if (consommeeA != null) {
            return EtatDeLInvitation.CONSOMMEE;
        }
        if (revoqueeA != null) {
            return EtatDeLInvitation.REVOQUEE;
        }
        return instant.isBefore(echeance) ? EtatDeLInvitation.ACTIVE : EtatDeLInvitation.ECHUE;
    }

    private static UUID identifiantTire(AleaDesInvitations alea) {
        ByteBuffer octets = ByteBuffer.wrap(alea.octets(JetonDInvitation.OCTETS));
        long fort = octets.getLong() & ~0xF000L | 0x4000L;
        long faible = octets.getLong() & 0x3FFFFFFFFFFFFFFFL | 0x8000000000000000L;
        return new UUID(fort, faible);
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return destination.usager();
    }

    public IdentifiantEtablissement etablissement() {
        return destination.etablissement();
    }

    public NatureDInvitation nature() {
        return destination.nature();
    }

    public Optional<ProcheInvite> proche() {
        return destination.proche();
    }

    public Secrets secrets() {
        return secrets;
    }

    public Cycle cycle() {
        return new Cycle(emiseA, echeance, emisePar, revoqueeA, revoqueePar, consommeeA);
    }
}
