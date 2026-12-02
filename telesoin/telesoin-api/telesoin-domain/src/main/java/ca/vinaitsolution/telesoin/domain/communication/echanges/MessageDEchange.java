package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un message d'un fil d'échanges, et son cycle de vie (ADR-0182) : envoyé, reçu, lu; modifié par son auteur, versions
 * gardées; supprimé par l'auteur ou un modérateur, sa place gardée. Les accusés et les réactions vivent à côté de lui.
 */
public final class MessageDEchange {

    /** Au-delà, ce n'est plus un message mais un document : il se joint en pièce. */
    public static final int LONGUEUR_MAXIMALE = 4000;

    private final Identite identite;
    private final Adresse adresse;
    private final List<VersionDuTexte> versions;
    private final List<PieceDEchange> pieces;
    private Suppression suppression;

    /** Qui a écrit quoi, où et quand : ce qui ne change jamais d'un message. */
    public record Identite(UUID identifiant, UUID fil, IdentifiantEtablissement etablissement, String auteur,
                           Instant envoyeLe) {

        public Identite {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(fil, "fil");
            Objects.requireNonNull(etablissement, "etablissement");
            Objects.requireNonNull(auteur, "auteur");
            Objects.requireNonNull(envoyeLe, "envoyeLe");
        }
    }

    /** Ce qu'on envoie : le texte, à qui, et les pièces déjà analysées. */
    public record Contenu(String texte, Adresse adresse, List<PieceDEchange> pieces) {

        public Contenu {
            texte = texte == null ? "" : texte.strip();
            adresse = Objects.requireNonNullElse(adresse, Adresse.PUBLIQUE);
            pieces = List.copyOf(Objects.requireNonNullElse(pieces, List.of()));
        }
    }

    private MessageDEchange(Identite identite, Adresse adresse, List<VersionDuTexte> versions,
                            List<PieceDEchange> pieces, Suppression suppression) {
        this.identite = identite;
        this.adresse = adresse;
        this.versions = new ArrayList<>(versions);
        this.pieces = List.copyOf(pieces);
        this.suppression = suppression;
    }

    /**
     * Écrit dans un fil. L'adresse est jugée avant que rien ne parte : un destinataire privé qui participe et n'est pas
     * l'auteur, un message auquel on répond qui est dans le fil lisible de l'auteur.
     *
     * @param lisibles les messages du fil que l'auteur peut lire
     */
    public static MessageDEchange envoyer(Identite identite, Fil fil, Contenu contenu,
                                          Collection<MessageDEchange> lisibles) {
        fil.exigerDEcrire(identite.auteur(), identite.envoyeLe());
        exigerUnTexte(contenu.texte(), !contenu.pieces().isEmpty());
        exigerLAdresse(identite, fil, contenu.adresse(), lisibles);
        return new MessageDEchange(identite, contenu.adresse(),
                List.of(new VersionDuTexte(1, contenu.texte(), identite.envoyeLe())), contenu.pieces(), null);
    }

    public static MessageDEchange reconstituer(Identite identite, Adresse adresse, List<VersionDuTexte> versions,
                                               List<PieceDEchange> pieces, Optional<Suppression> suppression) {
        if (versions.isEmpty()) {
            throw new IllegalArgumentException("Un message a toujours au moins une version de son texte.");
        }
        return new MessageDEchange(identite, adresse, versions, pieces, suppression.orElse(null));
    }

    private static void exigerUnTexte(String texte, boolean avecPieces) {
        if (texte.isEmpty() && !avecPieces) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.message-vide",
                    "Un message vide ne s'envoie pas : écrivez un texte ou joignez une pièce.");
        }
        if (texte.length() > LONGUEUR_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.message-trop-long",
                    "Un message compte au plus {{maximum}} caractères : joignez le reste en pièce.",
                    ParametreDeRefus.texte("maximum", String.valueOf(LONGUEUR_MAXIMALE)));
        }
    }

    private static void exigerLAdresse(Identite identite, Fil fil, Adresse adresse,
                                       Collection<MessageDEchange> lisibles) {
        Optional<String> prive = adresse.priveA();
        if (prive.isPresent() && prive.get().equals(identite.auteur())) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.prive-a-soi",
                    "Une réponse privée s'adresse à une autre personne que vous.");
        }
        if (prive.isPresent() && !fil.participeA(prive.get(), identite.envoyeLe())) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.prive-hors-du-fil",
                    "Une réponse privée s'adresse à une personne qui participe au fil.");
        }
        if (adresse.repondA().isPresent()
                && lisibles.stream().noneMatch(message -> message.identifiant().equals(adresse.repondA().get()))) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.reponse-hors-du-fil",
                    "Le message auquel vous répondez n'est pas dans ce fil.");
        }
    }

    /**
     * L'auteur modifie son texte : une version s'ajoute, les précédentes restent. Une modification ne remet pas le
     * message « non lu » : ce qui a été lu l'a été.
     */
    public VersionDuTexte modifier(String par, String texte, Instant le) {
        exigerNonSupprime();
        if (!identite.auteur().equals(par)) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.seul-l-auteur-modifie",
                    "Seul l'auteur modifie son message.");
        }
        String nouveau = texte == null ? "" : texte.strip();
        exigerUnTexte(nouveau, !pieces.isEmpty());
        if (nouveau.equals(texte())) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.aucun-changement",
                    "Aucun changement : le texte est le même.");
        }
        VersionDuTexte version = new VersionDuTexte(versions.size() + 1, nouveau, le);
        versions.add(version);
        return version;
    }

    /** L'auteur, ou un modérateur du groupe, supprime le message; sa place reste. */
    public Suppression supprimer(String par, boolean moderateur, Instant le) {
        exigerNonSupprime();
        if (!identite.auteur().equals(par) && !moderateur) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.suppression-reservee",
                    "Seul l'auteur, ou un modérateur du groupe, supprime un message.");
        }
        suppression = new Suppression(par, le);
        return suppression;
    }

    /** Un message supprimé ne se modifie, ne se réagit ni ne se supprime plus. */
    public void exigerNonSupprime() {
        if (suppression != null) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.message-supprime",
                    "Ce message est supprimé.");
        }
    }

    public UUID identifiant() {
        return identite.identifiant();
    }

    public UUID fil() {
        return identite.fil();
    }

    public IdentifiantEtablissement etablissement() {
        return identite.etablissement();
    }

    public String auteur() {
        return identite.auteur();
    }

    public Instant envoyeLe() {
        return identite.envoyeLe();
    }

    public Identite identite() {
        return identite;
    }

    public Adresse adresse() {
        return adresse;
    }

    /** Le texte en vigueur : celui de la dernière version. */
    public String texte() {
        return versions.get(versions.size() - 1).texte();
    }

    public List<VersionDuTexte> versions() {
        return List.copyOf(versions);
    }

    public boolean estModifie() {
        return versions.size() > 1;
    }

    /** L'instant de la dernière modification, s'il en a eu une. */
    public Optional<Instant> modifieLe() {
        return estModifie() ? Optional.of(versions.get(versions.size() - 1).ecriteLe()) : Optional.empty();
    }

    public List<PieceDEchange> pieces() {
        return pieces;
    }

    public Optional<Suppression> suppression() {
        return Optional.ofNullable(suppression);
    }

    public boolean estSupprime() {
        return suppression != null;
    }
}
