package ca.vinaitsolution.telesoin.application.piecejointe;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDesPiecesJointes;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.function.Function;

/**
 * Les pièces jointes du dossier pour son export (critères 3.7 et 3.8, ADR-0130) : celles du module des pièces jointes
 * (ADR-0061), sous la même garde que leur consultation — permission {@value #CONSULTER} et portée d'équipe.
 *
 * <p>Ne rend que les pièces <em>versées au dossier</em> : une pièce déposée par un partenaire en quarantaine, ou
 * refusée, vit hors de ce dépôt (ADR-0089) et n'en fait pas partie; une menace n'y entre jamais (ADR-0094). Le
 * contenu se déchiffre une pièce à la fois et se revérifie contre son empreinte, comme au téléchargement.
 *
 * <p>Non journalisée ici : seul l'export, qui la lit, laisse sa trace — comme les volets du dossier de santé lus par la
 * chronologie unifiée (ADR-0031).
 */
public class PiecesJointesAuDossier implements SourceDesPiecesJointes {

    static final String CONSULTER = "dossier-sante.pieces-jointes.consulter";

    private final DepotPiecesJointes depot;
    private final Contenus contenus;
    private final PorteeDuDossier portee;
    private final ConsulterLesReferentiels referentiels;

    /** Où vit le contenu chiffré, et par quoi il se déchiffre. */
    public record Contenus(EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement) {
    }

    public PiecesJointesAuDossier(DepotPiecesJointes depot, Contenus contenus, PorteeDuDossier portee,
                                  ConsulterLesReferentiels referentiels) {
        this.depot = depot;
        this.contenus = contenus;
        this.portee = portee;
        this.referentiels = referentiels;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("dossier-sante");
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte, usager));
    }

    @Override
    public List<PieceDuDossier> pieces(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaLecture(contexte, usager);
        Function<IdentifiantValeur, ValeurDeReferentiel> categories = referentiels.resolveur(
                contexte.etablissement(), CategorieDePieceJointe.REFERENTIEL);
        return depot.deLUsager(contexte, usager).stream()
                .map(piece -> exportee(piece, categories)).toList().reversed();
    }

    @Override
    public byte[] contenu(ContexteAutorisation contexte, IdentifiantUsager usager, PieceDuDossier piece) {
        exigerLaLecture(contexte, usager);
        if (piece.estRetiree()) {
            throw new RegleMetierViolee("refus.application.piecejointe.retiree-non-exportee",
                    "Une pièce retirée du dossier n'est pas livrée par son export.");
        }
        byte[] clair = contenus.chiffrement().dechiffrer(contexte.etablissement(),
                contenus.entrepot().lire(contexte.etablissement(), usager, piece.identifiant()));
        if (!JoindreAuDossier.empreinte(clair).equals(piece.fichier().empreinte())) {
            throw new IllegalStateException("Le contenu de la pièce " + piece.identifiant() + " ne correspond plus à "
                    + "son empreinte : l'export est interrompu plutôt que de livrer un fichier altéré.");
        }
        return clair;
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exiger(contexte, CONSULTER, usager);
    }

    private static PieceDuDossier exportee(PieceJointe piece,
                                           Function<IdentifiantValeur, ValeurDeReferentiel> categories) {
        PieceJointe.Fichier fichier = piece.fichier();
        return new PieceDuDossier(piece.identifiant(),
                new PieceDuDossier.Description(categories.apply(piece.description().categorie()).libelles()
                        .francais(), piece.description().titre()),
                new PieceDuDossier.Fichier(fichier.nom(), fichier.format().typeDuContenu(), fichier.taille(),
                        fichier.empreinte()),
                new PieceDuDossier.Depot(piece.depot().par(), piece.depot().le(), piece.depot().analyse().etat()
                        .name()),
                piece.retrait().map(retrait -> new PieceDuDossier.Retrait(retrait.par(), retrait.le(),
                        retrait.motif())));
    }
}
