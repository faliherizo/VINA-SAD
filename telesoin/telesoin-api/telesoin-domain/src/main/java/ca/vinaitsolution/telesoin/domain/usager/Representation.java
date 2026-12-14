package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * La représentation de l'usager par un tiers (US-646, ADR-0263) : qui le représente, à quel titre — la qualité, que
 * l'établissement administre en référentiel —, sur quelle pièce, et jusqu'à quand sans revue.
 *
 * <p>Le représentant agit par son propre compte de proche, jamais sous l'identité de l'usager, et son accès au dossier
 * passe par un consentement de portée « représentation » (ADR-0028), réévalué à chaque requête par
 * {@code AccesAuDossier}. La représentation tient ce consentement : y mettre fin le révoque. Désignée par invitation,
 * elle attend l'activation du compte, qui la lie.
 *
 * <p>Rien ne s'efface : la fin horodate la représentation, avec son motif.
 */
public final class Representation {

    static final int LONGUEUR_DU_NOM = 128;
    static final int MOIS_D_ECHEANCE_MAXIMUM = 60;

    private final UUID identifiant;
    private final IdentifiantUsager usager;
    private final IdentifiantEtablissement etablissement;
    private final String nom;
    private final GesteDuPersonnel designation;
    private final Optional<UUID> invitation;
    private IdentifiantValeur qualite;
    private Optional<PieceJustificative> piece;
    private LocalDate echeanceDeRevue;
    private Optional<String> compte;
    private Optional<UUID> consentement;
    private Optional<GesteDuPersonnel> derniereRevue;
    private Optional<Instant> avisDeRevueLe;
    private Optional<Instant> avisDeSeuilLe;
    private Optional<Fin> fin;

    /** À quelle fiche, et qui, par le nom que l'équipe lui connaît. */
    public record Ouverture(IdentifiantUsager usager, IdentifiantEtablissement etablissement, String nom) {
    }

    /**
     * La qualité, telle que le référentiel la décrit aujourd'hui, la pièce et l'échéance de revue.
     *
     * @throws PieceJustificativeExigee si la qualité exige une pièce et qu'elle manque
     */
    public record Titre(QualiteDeRepresentation qualite, Optional<PieceJustificative> piece, LocalDate echeance) {

        public Titre {
            Objects.requireNonNull(qualite, "qualite");
            piece = piece == null ? Optional.empty() : piece;
            if (qualite.exigeUnePiece() && piece.isEmpty()) {
                throw new PieceJustificativeExigee();
            }
        }
    }

    /** Le titre tel que la persistance le retient : la qualité par sa seule valeur du référentiel. */
    public record TitreRetenu(IdentifiantValeur qualite, Optional<PieceJustificative> piece, LocalDate echeance) {
    }

    /**
     * Le lien au représentant : son compte et son consentement, ou l'invitation qui les fera naître.
     */
    public record Lien(Optional<String> compte, Optional<UUID> consentement, Optional<UUID> invitation) {

        public static Lien parCompte(String compte, UUID consentement) {
            return new Lien(Optional.of(compte), Optional.of(consentement), Optional.empty());
        }

        public static Lien parInvitation(UUID invitation) {
            return new Lien(Optional.empty(), Optional.empty(), Optional.of(invitation));
        }
    }

    /** Pourquoi et par quel geste la représentation a pris fin. */
    public record Fin(MotifDeFinDeRepresentation motif, GesteDuPersonnel geste) {
    }

    /** Les avis donnés à l'équipe par le traitement quotidien, que la persistance retient. */
    public record Avis(Optional<Instant> revueLe, Optional<Instant> seuilLe) {

        public static final Avis AUCUN = new Avis(Optional.empty(), Optional.empty());
    }

    /** Ce qui se reconstitue, au-delà de l'ouverture, du titre et du lien. */
    public record Suite(GesteDuPersonnel designation, Optional<GesteDuPersonnel> derniereRevue, Avis avis,
                        Optional<Fin> fin) {
    }

    /** Tout ce qui se reconstitue au-delà de l'ouverture : le titre, le lien et la suite. */
    public record Etat(TitreRetenu titre, Lien lien, Suite suite) {
    }

    private Representation(UUID identifiant, Ouverture ouverture, Etat etat) {
        this.identifiant = Objects.requireNonNull(identifiant, "identifiant");
        this.usager = Objects.requireNonNull(ouverture.usager(), "usager");
        this.etablissement = Objects.requireNonNull(ouverture.etablissement(), "etablissement");
        this.nom = ouverture.nom();
        this.qualite = Objects.requireNonNull(etat.titre().qualite(), "qualite");
        this.piece = etat.titre().piece();
        this.echeanceDeRevue = Objects.requireNonNull(etat.titre().echeance(), "echeance");
        this.compte = etat.lien().compte();
        this.consentement = etat.lien().consentement();
        this.invitation = etat.lien().invitation();
        this.designation = Objects.requireNonNull(etat.suite().designation(), "designation");
        this.derniereRevue = etat.suite().derniereRevue();
        this.avisDeRevueLe = etat.suite().avis().revueLe();
        this.avisDeSeuilLe = etat.suite().avis().seuilLe();
        this.fin = etat.suite().fin();
    }

    /** Le représentant désigné : qui, à quel titre. */
    public record Designation(Ouverture ouverture, Titre titre) {
    }

    /**
     * Désigne le représentant, par son compte déjà ouvert ou par l'invitation qui l'ouvrira.
     *
     * @throws NomDuRepresentantInvalide si le nom manque ou dépasse 128 caractères
     * @throws EcheanceDeRevueInvalide   si l'échéance n'est pas après le jour du geste, ou au-delà de 60 mois
     */
    public static Representation designer(UUID identifiant, Designation designation, Lien lien,
                                          GesteDuPersonnel geste) {
        Ouverture ouverture = designation.ouverture();
        String nom = ouverture.nom() == null ? "" : ouverture.nom().strip();
        if (nom.isEmpty() || nom.length() > LONGUEUR_DU_NOM) {
            throw new NomDuRepresentantInvalide();
        }
        Titre titre = designation.titre();
        exigerUneEcheanceValable(titre.echeance(), geste.jour());
        return new Representation(identifiant, new Ouverture(ouverture.usager(), ouverture.etablissement(), nom),
                new Etat(new TitreRetenu(titre.qualite().valeur(), titre.piece(), titre.echeance()), lien,
                        new Suite(geste, Optional.empty(), Avis.AUCUN, Optional.empty())));
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs d'infrastructure. */
    public static Representation reconstituer(UUID identifiant, Ouverture ouverture, Etat etat) {
        return new Representation(identifiant, ouverture, etat);
    }

    private static void exigerUneEcheanceValable(LocalDate echeance, LocalDate jour) {
        if (echeance == null || !echeance.isAfter(jour) || echeance.isAfter(jour.plusMonths(MOIS_D_ECHEANCE_MAXIMUM))) {
            throw new EcheanceDeRevueInvalide();
        }
    }

    /**
     * Lie au compte que l'activation de l'invitation vient d'ouvrir, et au consentement né avec lui.
     *
     * @throws RepresentationSansInvitationEnAttente si la représentation n'attend aucune activation
     */
    public void lier(String compteOuvert, UUID consentementNe) {
        if (invitation.isEmpty() || compte.isPresent() || fin.isPresent()) {
            throw new RepresentationSansInvitationEnAttente();
        }
        compte = Optional.of(Objects.requireNonNull(compteOuvert, "compte"));
        consentement = Optional.of(Objects.requireNonNull(consentementNe, "consentement"));
    }

    /**
     * Révise la représentation : la qualité confirmée ou corrigée, la pièce revue, une nouvelle échéance. L'avis de
     * revue déjà donné ne vaut plus.
     *
     * @throws RepresentationTerminee  si elle a pris fin
     * @throws EcheanceDeRevueInvalide si la nouvelle échéance n'est pas après le jour du geste, ou au-delà de 60 mois
     */
    public void reviser(Titre titre, GesteDuPersonnel geste) {
        exigerEnVigueur();
        exigerUneEcheanceValable(titre.echeance(), geste.jour());
        qualite = titre.qualite().valeur();
        piece = titre.piece();
        echeanceDeRevue = titre.echeance();
        derniereRevue = Optional.of(geste);
        avisDeRevueLe = Optional.empty();
    }

    /**
     * Met fin à la représentation, pour ce motif.
     *
     * @throws RepresentationTerminee si elle a déjà pris fin
     */
    public void terminer(MotifDeFinDeRepresentation motif, GesteDuPersonnel geste) {
        exigerEnVigueur();
        fin = Optional.of(new Fin(Objects.requireNonNull(motif, "motif"), Objects.requireNonNull(geste, "geste")));
    }

    /** Retient que l'équipe a été avisée de la revue à faire. */
    public void noterLAvisDeRevue(Instant le) {
        avisDeRevueLe = Optional.of(le);
    }

    /** Retient que l'équipe a été avisée que l'usager a atteint le seuil d'âge. */
    public void noterLAvisDeSeuil(Instant le) {
        avisDeSeuilLe = Optional.of(le);
    }

    private void exigerEnVigueur() {
        if (fin.isPresent()) {
            throw new RepresentationTerminee();
        }
    }

    /** L'état de la représentation ce jour, le préavis de revue de l'établissement compris. */
    public EtatDeLaRepresentation etatLe(LocalDate jour, int preavisDeRevueEnJours) {
        if (fin.isPresent()) {
            return EtatDeLaRepresentation.TERMINEE;
        }
        if (compte.isEmpty()) {
            return EtatDeLaRepresentation.EN_ATTENTE_DE_L_ACTIVATION;
        }
        if (jour.isAfter(echeanceDeRevue)) {
            return EtatDeLaRepresentation.REVUE_ECHUE;
        }
        if (!jour.isBefore(echeanceDeRevue.minusDays(preavisDeRevueEnJours))) {
            return EtatDeLaRepresentation.A_REVISER;
        }
        return EtatDeLaRepresentation.EN_VIGUEUR;
    }

    public boolean estEnVigueur() {
        return fin.isEmpty();
    }

    public UUID identifiant() {
        return identifiant;
    }

    public IdentifiantUsager usager() {
        return usager;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String nom() {
        return nom;
    }

    /** La qualité, par sa valeur du référentiel {@value QualiteDeRepresentation#REFERENTIEL}. */
    public IdentifiantValeur qualite() {
        return qualite;
    }

    public Optional<PieceJustificative> piece() {
        return piece;
    }

    public LocalDate echeanceDeRevue() {
        return echeanceDeRevue;
    }

    public GesteDuPersonnel designation() {
        return designation;
    }

    public TitreRetenu titre() {
        return new TitreRetenu(qualite, piece, echeanceDeRevue);
    }

    public Lien lien() {
        return new Lien(compte, consentement, invitation);
    }

    public Optional<GesteDuPersonnel> derniereRevue() {
        return derniereRevue;
    }

    public Avis avis() {
        return new Avis(avisDeRevueLe, avisDeSeuilLe);
    }

    public Optional<Fin> fin() {
        return fin;
    }
}
