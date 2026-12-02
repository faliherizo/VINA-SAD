package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Un fil d'échanges entre intervenants, et avec les partenaires qu'un groupe transverse admet (addenda 1, Q35;
 * ADR-0182). Transposé de la conversation d'Urgences-Santé : la règle de lecture (on ne lit que ce qui a été écrit
 * pendant qu'on participait), qui écrit, qui gère, le fil à deux unique.
 *
 * <p>Trois natures, trois compositions : le groupe d'une équipe reçoit ses membres de l'organisation à chaque lecture
 * ({@link #composeDe}), sans double saisie; le groupe transverse se compose par ses modérateurs; le fil à deux compte
 * exactement deux personnes et ne se recompose pas. Un fil s'archive, il ne s'efface pas; archivé, il ne s'écrit plus.
 */
public final class Fil {

    /** Au-delà, le nom d'un groupe déborde la colonne des discussions. */
    public static final int NOM_MAXIMAL = 80;

    private final Etat etat;
    private final List<Participation> participations;
    private Instant archiveLe;

    /** Ce qui fait un fil, tel qu'il se range et se relit. */
    public record Etat(UUID identifiant, IdentifiantEtablissement etablissement, NatureDuFil nature, String nom,
                       Optional<IdentifiantEquipe> equipe, String creePar, Instant creeLe) {

        public Etat {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(etablissement, "etablissement");
            Objects.requireNonNull(nature, "nature");
            Objects.requireNonNull(creePar, "creePar");
            Objects.requireNonNull(creeLe, "creeLe");
            equipe = Objects.requireNonNullElse(equipe, Optional.empty());
        }
    }

    /** Qui crée, où, quand, et la source des identifiants : le domaine n'en tire aucun lui-même. */
    public record Creation(IdentifiantEtablissement etablissement, String par, Instant le, Supplier<UUID> identifiants) {
    }

    /** Une personne à faire entrer dans un groupe transverse, par un modérateur. */
    public record Invitation(String compte, RoleDansLeFil role, Optional<UUID> partenaire, String par) {
    }

    /** Un changement de rôle : la participation close, et celle qui lui succède au même instant. */
    public record Remplacement(Participation close, Participation nouvelle) {
    }

    private Fil(Etat etat, Collection<Participation> participations, Instant archiveLe) {
        this.etat = etat;
        this.participations = new ArrayList<>(participations);
        this.archiveLe = archiveLe;
    }

    /** Le groupe d'une équipe; ses membres viennent de l'organisation, à chaque lecture. */
    public static Fil dEquipe(Creation creation, IdentifiantEquipe equipe, String nom) {
        Objects.requireNonNull(equipe, "equipe");
        return new Fil(new Etat(creation.identifiants().get(), creation.etablissement(), NatureDuFil.EQUIPE, nom(nom),
                Optional.of(equipe), creation.par(), creation.le()), List.of(), null);
    }

    /** Un groupe transverse; celui qui le crée en est le premier modérateur. */
    public static Fil transverse(Creation creation, String nom) {
        Fil fil = new Fil(new Etat(creation.identifiants().get(), creation.etablissement(), NatureDuFil.TRANSVERSE,
                nom(nom), Optional.empty(), creation.par(), creation.le()), List.of(), null);
        fil.participations.add(Participation.ouverte(creation.identifiants().get(), creation.par(),
                RoleDansLeFil.MODERATEUR, creation.le()));
        return fil;
    }

    /** Le fil à deux entre celui qui l'ouvre et une autre personne; jamais avec soi-même. */
    public static Fil aDeux(Creation creation, String autre) {
        if (autre == null || autre.isBlank() || autre.strip().equals(creation.par())) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.fil-a-deux-avec-une-autre-personne",
                    "Un fil à deux s'ouvre avec une autre personne que vous.");
        }
        Fil fil = new Fil(new Etat(creation.identifiants().get(), creation.etablissement(), NatureDuFil.A_DEUX, null,
                Optional.empty(), creation.par(), creation.le()), List.of(), null);
        fil.participations.add(Participation.ouverte(creation.identifiants().get(), creation.par(),
                RoleDansLeFil.MEMBRE, creation.le()));
        fil.participations.add(Participation.ouverte(creation.identifiants().get(), autre, RoleDansLeFil.MEMBRE,
                creation.le()));
        return fil;
    }

    public static Fil reconstituer(Etat etat, Collection<Participation> participations, Optional<Instant> archiveLe) {
        return new Fil(etat, participations, archiveLe.orElse(null));
    }

    private static String nom(String brut) {
        String nom = brut == null ? "" : brut.strip();
        if (nom.isEmpty() || nom.length() > NOM_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.nom-du-groupe-borne",
                    "Le nom d'un groupe compte de 1 à {{maximum}} caractères.",
                    ParametreDeRefus.texte("maximum", String.valueOf(NOM_MAXIMAL)));
        }
        return nom;
    }

    /**
     * Le groupe d'une équipe, composé des membres qu'elle a aujourd'hui; tout autre fil est rendu tel quel. Les membres
     * d'une équipe lisent tout son fil : l'équipe est le lieu de la continuité, non un comité daté.
     */
    public Fil composeDe(Set<String> membres) {
        if (etat.nature() != NatureDuFil.EQUIPE) {
            return this;
        }
        List<Participation> composees = membres.stream().map(membre -> Participation.ouverte(
                UUID.nameUUIDFromBytes((etat.identifiant() + "/" + membre).getBytes(StandardCharsets.UTF_8)),
                membre, RoleDansLeFil.MEMBRE, etat.creeLe())).toList();
        return new Fil(etat, composees, archiveLe);
    }

    /** Vrai si la personne participe à cet instant. */
    public boolean participeA(String compte, Instant instant) {
        return participations.stream().anyMatch(p -> p.compte().equals(compte) && p.estActiveA(instant));
    }

    /** Vrai si la personne a participé, un jour, à ce fil : elle peut l'ouvrir et y relire sa part. */
    public boolean connait(String compte) {
        return participations.stream().anyMatch(p -> p.compte().equals(compte));
    }

    /** Dans la fenêtre de participation du lecteur, et pas privé à un autre que lui. */
    public boolean dansLaPortee(String lecteur, MessageDEchange message) {
        return participeA(lecteur, message.envoyeLe()) && message.adresse().visiblePar(lecteur, message.auteur());
    }

    public boolean estModerateur(String compte, Instant instant) {
        return participations.stream()
                .anyMatch(p -> p.compte().equals(compte) && p.estModeratrice() && p.estActiveA(instant));
    }

    public boolean peutEcrire(String compte, Instant instant) {
        return archiveLe == null && participeA(compte, instant);
    }

    /** Refuse d'écrire dans un fil archivé, ou à qui n'y participe plus. */
    public void exigerDEcrire(String compte, Instant instant) {
        if (archiveLe != null) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.fil-archive",
                    "Ce fil est archivé : il se relit, il ne s'écrit plus.");
        }
        if (!participeA(compte, instant)) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.vous-ne-participez-plus",
                    "Vous ne participez plus à ce fil.");
        }
    }

    /** Les personnes qui participent à cet instant, dans l'ordre de leur arrivée. */
    public Set<String> participantsA(Instant instant) {
        Set<String> presents = new LinkedHashSet<>();
        participations.stream().filter(p -> p.estActiveA(instant)).forEach(p -> presents.add(p.compte()));
        return presents;
    }

    /**
     * Les destinataires d'un message : son destinataire privé, ou les participants à l'envoi, l'auteur excepté. Qui
     * arrive après n'était pas là pour le recevoir.
     */
    public Set<String> destinataires(MessageDEchange message) {
        if (message.adresse().estPrivee()) {
            return Set.of(message.adresse().priveA().orElseThrow());
        }
        Set<String> destinataires = participantsA(message.envoyeLe());
        destinataires.remove(message.auteur());
        return destinataires;
    }

    /** Fait entrer une personne dans un groupe transverse; seul un modérateur le fait. */
    public Participation inviter(Invitation invitation, UUID identifiant, Instant le) {
        exigerLaGestion(invitation.par(), le);
        if (participeA(invitation.compte(), le)) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.participe-deja",
                    "Cette personne participe déjà au groupe.");
        }
        Participation nouvelle = new Participation(identifiant, invitation.compte(), invitation.role(),
                invitation.partenaire(), le, Optional.empty());
        participations.add(nouvelle);
        return nouvelle;
    }

    /** Change le rôle d'une personne du groupe : la participation se clôt, une autre lui succède au même instant. */
    public Remplacement changerLeRole(Invitation invitation, UUID identifiant, Instant le) {
        exigerLaGestion(invitation.par(), le);
        Participation actuelle = participationActive(invitation.compte(), le);
        if (actuelle.role() == invitation.role()) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.role-inchange",
                    "Cette personne a déjà ce rôle dans le groupe.");
        }
        exigerUnAutreModerateur(actuelle, le);
        Participation nouvelle = new Participation(identifiant, actuelle.compte(), invitation.role(),
                actuelle.partenaire(), le, Optional.empty());
        Participation close = clore(actuelle, le);
        participations.add(nouvelle);
        return new Remplacement(close, nouvelle);
    }

    /** On quitte soi-même un groupe transverse; en retirer un autre revient à un modérateur. */
    public Participation retirer(String compte, String par, Instant le) {
        if (etat.nature() != NatureDuFil.TRANSVERSE) {
            throw compositionFigee();
        }
        if (!compte.equals(par)) {
            exigerLaGestion(par, le);
        }
        Participation actuelle = participationActive(compte, le);
        exigerUnAutreModerateur(actuelle, le);
        return clore(actuelle, le);
    }

    /** Archive le fil : un modérateur pour un groupe transverse, l'une des deux personnes pour un fil à deux. */
    public void archiver(String par, Instant le) {
        if (archiveLe != null) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.fil-deja-archive",
                    "Ce fil est déjà archivé.");
        }
        boolean permis = switch (etat.nature()) {
            case EQUIPE -> false;
            case TRANSVERSE -> estModerateur(par, le);
            case A_DEUX -> participeA(par, le);
        };
        if (!permis) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.archivage-reserve",
                    "Un groupe d'équipe suit son équipe; un groupe transverse s'archive par un modérateur, un fil à "
                            + "deux par l'une de ses deux personnes.");
        }
        archiveLe = le;
    }

    /**
     * Le fil à deux actif entre ces deux personnes : il n'y en a jamais deux. Un fil archivé ne se rouvre pas, un
     * nouveau naît.
     */
    public static Optional<Fil> filADeux(Collection<Fil> fils, String moi, String autre, Instant instant) {
        return fils.stream()
                .filter(fil -> fil.nature() == NatureDuFil.A_DEUX && !fil.estArchive())
                .filter(fil -> fil.participeA(moi, instant) && fil.participeA(autre, instant))
                .findFirst();
    }

    private void exigerLaGestion(String par, Instant le) {
        if (etat.nature() != NatureDuFil.TRANSVERSE) {
            throw compositionFigee();
        }
        if (archiveLe != null) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.fil-archive",
                    "Ce fil est archivé : il se relit, il ne s'écrit plus.");
        }
        if (!estModerateur(par, le)) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.reserve-aux-moderateurs",
                    "Seul un modérateur du groupe en tient la liste.");
        }
    }

    private static RegleMetierViolee compositionFigee() {
        return new RegleMetierViolee("refus.domaine.communication.echanges.composition-figee",
                "Un groupe d'équipe suit les membres de l'équipe, un fil à deux ne se recompose pas : seul un "
                        + "groupe transverse se compose.");
    }

    private Participation participationActive(String compte, Instant le) {
        return participations.stream().filter(p -> p.compte().equals(compte) && p.estActiveA(le)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.communication.echanges.ne-participe-pas",
                        "Cette personne ne participe pas au groupe."));
    }

    /** Le dernier modérateur ne part pas : un groupe sans modérateur ne se tiendrait plus. */
    private void exigerUnAutreModerateur(Participation partante, Instant le) {
        boolean autre = participations.stream().anyMatch(p -> p != partante && p.estModeratrice() && p.estActiveA(le));
        if (partante.estModeratrice() && !autre) {
            throw new RegleMetierViolee("refus.domaine.communication.echanges.dernier-moderateur",
                    "Le dernier modérateur ne quitte pas le groupe : nommez-en un autre d'abord.");
        }
    }

    private Participation clore(Participation actuelle, Instant le) {
        Participation close = actuelle.close(le);
        participations.set(participations.indexOf(actuelle), close);
        return close;
    }

    public UUID identifiant() {
        return etat.identifiant();
    }

    public IdentifiantEtablissement etablissement() {
        return etat.etablissement();
    }

    public NatureDuFil nature() {
        return etat.nature();
    }

    /** Le nom d'un groupe; vide pour un fil à deux, que l'écran nomme par l'autre personne. */
    public Optional<String> nom() {
        return Optional.ofNullable(etat.nom());
    }

    public Optional<IdentifiantEquipe> equipe() {
        return etat.equipe();
    }

    public String creePar() {
        return etat.creePar();
    }

    public Instant creeLe() {
        return etat.creeLe();
    }

    public Optional<Instant> archiveLe() {
        return Optional.ofNullable(archiveLe);
    }

    public boolean estArchive() {
        return archiveLe != null;
    }

    public List<Participation> participations() {
        return List.copyOf(participations);
    }

    public Etat etat() {
        return etat;
    }
}
