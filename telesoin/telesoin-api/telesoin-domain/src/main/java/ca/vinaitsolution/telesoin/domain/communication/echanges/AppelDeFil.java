package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un appel audio ou vidéo lancé depuis un fil : à deux ou de groupe (ADR-0182, l'appel de groupe d'Urgences-Santé).
 *
 * <p>Le domaine tient la <em>session</em> : qui est invité, qui est présent, depuis quand. La voix et l'image passent
 * par le relais média existant, sous un jeton court émis après ces règles; aucun appel n'est jamais enregistré. Les
 * instants sont toujours passés en paramètre : le domaine ne lit pas l'horloge.
 */
public final class AppelDeFil {

    /** Le même délai que l'appel avec un usager : au-delà, un appel que personne n'a rejoint est manqué. */
    public static final Duration DELAI_DE_SONNERIE = Duration.ofMinutes(2);
    /** Au-delà, ce n'est plus un appel mais une réunion, que la voix seule ne tient plus. */
    public static final int PARTICIPANTS_MAXIMUM = 12;

    private final Lancement lancement;
    private final List<Invite> invites;
    private EtatDeLAppelDeFil etat;
    private Instant debuteLe;
    private Instant termineLe;

    /** Ce qui ne change jamais d'un appel : où, par qui, quand, avec ou sans image. */
    public record Lancement(UUID identifiant, UUID fil, IdentifiantEtablissement etablissement, String lancePar,
                            Instant lanceLe, boolean avecVideo) {

        public Lancement {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(fil, "fil");
            Objects.requireNonNull(etablissement, "etablissement");
            Objects.requireNonNull(lancePar, "lancePar");
            Objects.requireNonNull(lanceLe, "lanceLe");
        }
    }

    /** Une personne invitée, et où elle en est. */
    public record Invite(String compte, EtatDeLInvite etat, Optional<Instant> rejointLe, Optional<Instant> partiLe) {

        public Invite {
            Objects.requireNonNull(compte, "compte");
            Objects.requireNonNull(etat, "etat");
            rejointLe = Objects.requireNonNullElse(rejointLe, Optional.empty());
            partiLe = Objects.requireNonNullElse(partiLe, Optional.empty());
        }

        Invite vers(EtatDeLInvite nouvel, Optional<Instant> rejoint, Optional<Instant> parti) {
            return new Invite(compte, nouvel, rejoint, parti);
        }
    }

    /** L'état persisté d'un appel, pour le reconstituer. */
    public record Deroulement(EtatDeLAppelDeFil etat, Optional<Instant> debuteLe, Optional<Instant> termineLe,
                              List<Invite> invites) {
    }

    private AppelDeFil(Lancement lancement, Deroulement deroulement) {
        this.lancement = lancement;
        this.invites = new ArrayList<>(deroulement.invites());
        this.etat = deroulement.etat();
        this.debuteLe = deroulement.debuteLe().orElse(null);
        this.termineLe = deroulement.termineLe().orElse(null);
    }

    /**
     * Lance un appel depuis un fil où l'on écrit : l'appelant entre d'office, les autres participants actifs sont
     * invités. Seul, on n'appelle personne.
     */
    public static AppelDeFil lancer(Lancement lancement, Fil fil) {
        fil.exigerDEcrire(lancement.lancePar(), lancement.lanceLe());
        List<Invite> invites = new ArrayList<>();
        invites.add(new Invite(lancement.lancePar(), EtatDeLInvite.PRESENT, Optional.of(lancement.lanceLe()),
                Optional.empty()));
        fil.participantsA(lancement.lanceLe()).stream().filter(compte -> !compte.equals(lancement.lancePar()))
                .forEach(compte -> invites.add(new Invite(compte, EtatDeLInvite.INVITE, Optional.empty(),
                        Optional.empty())));
        if (invites.size() < 2) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.appel-sans-personne",
                    "Personne d'autre ne participe à ce fil : il n'y a personne à appeler.");
        }
        if (invites.size() > PARTICIPANTS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.appel-trop-nombreux",
                    "Un appel de groupe réunit au plus {{maximum}} personnes.",
                    ParametreDeRefus.texte("maximum", String.valueOf(PARTICIPANTS_MAXIMUM)));
        }
        return new AppelDeFil(lancement, new Deroulement(EtatDeLAppelDeFil.SONNE, Optional.empty(), Optional.empty(),
                invites));
    }

    public static AppelDeFil reconstituer(Lancement lancement, Deroulement deroulement) {
        return new AppelDeFil(lancement, deroulement);
    }

    /** Entre dans l'appel; la deuxième personne présente le fait passer « en cours ». */
    public void rejoindre(String compte, Instant le) {
        Invite moi = exigerLInvite(compte, le);
        if (moi.etat() == EtatDeLInvite.PRESENT) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.deja-dans-l-appel",
                    "Vous êtes déjà dans l'appel.");
        }
        remplacer(moi.vers(EtatDeLInvite.PRESENT, Optional.of(le), Optional.empty()));
        if (debuteLe == null) {
            debuteLe = le;
        }
        etat = EtatDeLAppelDeFil.EN_COURS;
    }

    /** Sort de l'appel; le dernier présent qui part le termine — manqué si personne ne l'avait rejoint. */
    public void quitter(String compte, Instant le) {
        Invite moi = exigerLInvite(compte, le);
        if (moi.etat() != EtatDeLInvite.PRESENT) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.pas-dans-l-appel",
                    "Vous n'êtes pas dans l'appel.");
        }
        remplacer(moi.vers(EtatDeLInvite.PARTI, moi.rejointLe(), Optional.of(le)));
        if (presents() == 0) {
            etat = debuteLe == null ? EtatDeLAppelDeFil.MANQUE : EtatDeLAppelDeFil.TERMINE;
            termineLe = le;
        }
    }

    /** Laisse sonner : seule une personne invitée qui n'a pas encore répondu le fait. */
    public void ignorer(String compte, Instant le) {
        Invite moi = exigerLInvite(compte, le);
        if (moi.etat() != EtatDeLInvite.INVITE) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.ignorer-reserve",
                    "Seule une personne à qui l'appel sonne encore peut le laisser sonner.");
        }
        remplacer(moi.vers(EtatDeLInvite.IGNORE, Optional.empty(), Optional.empty()));
    }

    /**
     * Constate la sonnerie expirée : un appel qui sonne depuis le délai sans que personne ne l'ait rejoint est manqué.
     *
     * @return vrai si l'appel vient de passer « manqué »
     */
    public boolean expirerSi(Instant maintenant) {
        if (etat != EtatDeLAppelDeFil.SONNE || maintenant.isBefore(lancement.lanceLe().plus(DELAI_DE_SONNERIE))) {
            return false;
        }
        invites.replaceAll(invite -> invite.etat() == EtatDeLInvite.PRESENT
                ? invite.vers(EtatDeLInvite.PARTI, invite.rejointLe(), Optional.of(maintenant)) : invite);
        etat = EtatDeLAppelDeFil.MANQUE;
        termineLe = maintenant;
        return true;
    }

    private Invite exigerLInvite(String compte, Instant le) {
        expirerSi(le);
        if (etat.estTerminal()) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.appel-fini",
                    "Cet appel est fini : il ne se rejoint plus.");
        }
        return invite(compte).orElseThrow(() -> new RegleMetierViolee(
                "refus.domaine.communication.echanges.pas-invite", "Vous n'êtes pas invité à cet appel."));
    }

    private void remplacer(Invite nouvel) {
        invites.replaceAll(invite -> invite.compte().equals(nouvel.compte()) ? nouvel : invite);
    }

    public Optional<Invite> invite(String compte) {
        return invites.stream().filter(invite -> invite.compte().equals(compte)).findFirst();
    }

    public boolean estInvite(String compte) {
        return invite(compte).isPresent();
    }

    /** Vrai si l'appel sonne à cette personne : invitée, sans réponse, l'appel encore vivant. */
    public boolean sonnePour(String compte, Instant maintenant) {
        return !etat.estTerminal() && !maintenant.isBefore(lancement.lanceLe())
                && (etat != EtatDeLAppelDeFil.SONNE || maintenant.isBefore(lancement.lanceLe().plus(DELAI_DE_SONNERIE)))
                && invite(compte).map(invite -> invite.etat() == EtatDeLInvite.INVITE).orElse(false);
    }

    public long presents() {
        return invites.stream().filter(invite -> invite.etat() == EtatDeLInvite.PRESENT).count();
    }

    /** Le temps parlé, de l'arrivée de la deuxième personne à la fin; vide si l'appel n'a pas eu lieu ou dure encore. */
    public Optional<Duration> duree() {
        return debuteLe == null || termineLe == null ? Optional.empty()
                : Optional.of(Duration.between(debuteLe, termineLe));
    }

    /** Le nom de salle remis au serveur média : opaque, il ne dit rien du fil ni de l'établissement. */
    public String nomDeSalle() {
        return "echange-" + lancement.identifiant();
    }

    public UUID identifiant() {
        return lancement.identifiant();
    }

    public UUID fil() {
        return lancement.fil();
    }

    public Lancement lancement() {
        return lancement;
    }

    public EtatDeLAppelDeFil etat() {
        return etat;
    }

    public Optional<Instant> debuteLe() {
        return Optional.ofNullable(debuteLe);
    }

    public Optional<Instant> termineLe() {
        return Optional.ofNullable(termineLe);
    }

    public List<Invite> invites() {
        return List.copyOf(invites);
    }
}
