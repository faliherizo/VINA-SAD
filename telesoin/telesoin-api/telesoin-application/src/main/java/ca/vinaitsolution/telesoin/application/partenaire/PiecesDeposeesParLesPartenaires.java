package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.DossierPourLesPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Fichier;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Trace;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Les pièces que les partenaires déposent depuis leur portail (critère 8.4, ADR-0089). Le fichier, contrôlé à la
 * réception et soumis au contrôle antivirus (ADR-0094 : une menace, ou un fichier non analysé que la règle refuse,
 * n'entre pas, et la tentative est journalisée avec le verdict), attend en quarantaine : l'équipe qui suit le mandat le télécharge,
 * puis l'accepte — il est alors versé au dossier par le mécanisme des pièces jointes (ADR-0061) — ou le refuse avec
 * un motif. Le partenaire voit l'état de ses dépôts.
 */
public class PiecesDeposeesParLesPartenaires {

    private final AccesAuxPartenaires acces;
    private final DepotPiecesDeposees depots;
    private final Reception reception;

    /** Le contrôle antivirus des fichiers reçus et le dossier qui les garde en quarantaine puis les reçoit. */
    public record Reception(ControleAntivirus antivirus, DossierPourLesPiecesDeposees dossier) {
    }

    public PiecesDeposeesParLesPartenaires(SourcesDesPartenaires sources, DepotPiecesDeposees depots,
                                           Reception reception) {
        this.acces = new AccesAuxPartenaires(sources);
        this.depots = depots;
        this.reception = reception;
    }

    /** Ce que le partenaire envoie : un titre, le nom et le type déclarés du fichier, et son contenu. */
    public record CommandeDepot(String titre, String nomDuFichier, String typeDeclare, byte[] contenu) {
    }

    /** Une pièce déposée, telle que le partenaire ou l'équipe la voit. */
    public record VueDepot(String identifiant, String mandat, String titre, String nomDuFichier, String typeDuContenu,
                           long taille, String empreinte, String analyse, String detailDeLAnalyse, String deposePar,
                           String deposeLe, String etat, String motif, String decidePar, String decideLe) {
    }

    /** Les pièces déposées sur un mandat, et les catégories où l'équipe peut en verser une au dossier. */
    public record VueDepotsDuMandat(String mandat, List<VueDepot> depots,
                                    List<DossierPourLesPiecesDeposees.Categorie> categories) {
    }

    /** Le résultat d'une acceptation, dont l'entrée de journal dit l'état de l'analyse antivirus. */
    public record VueAcceptation(String pieceAuDossier, String analyse, VueDepotsDuMandat file)
            implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "Pièce versée au dossier (" + pieceAuDossier + "); analyse antivirus : " + analyse;
        }
    }

    @Journalise(ActeJournalise.DEPOSER_UNE_PIECE_PAR_LE_PARTENAIRE)
    public List<VueDepot> deposer(ContexteAutorisation contexte, String mandat, CommandeDepot commande) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.DEPOT_DE_PIECES);
        Mandat lu = acces.mandatDuPartenaire(contexte, mandat, auPortail.partenaire());
        lu.exigerEnCours();
        auPortail.regles().exigerLeMandatDansLaDuree(lu.confieLe(), acces.maintenant(contexte));
        acces.exigerLePartage(contexte, lu.usager());
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.partenaire.joignez-fichier-donnez-lui-titre",
                    "Joignez un fichier et donnez-lui un titre.");
        }
        Analyse analyse = reception.antivirus().exigerAdmissible(commande.nomDuFichier(), commande.contenu());
        Fichier fichier = Fichier.recu(commande.titre(), commande.nomDuFichier(), commande.typeDeclare(),
                commande.contenu());
        PieceDeposeeParLePartenaire recu = PieceDeposeeParLePartenaire.deposer(acces.nouvelIdentifiant(), lu,
                fichier, analyse, new Trace(contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        reception.dossier().mettreEnQuarantaine(contexte, recu, commande.contenu());
        depots.ajouter(recu);
        return mesDepots(contexte);
    }

    /** Au portail : les pièces déposées sur les mandats du partenaire de la personne, et leur état. */
    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_PARTENAIRE)
    public List<VueDepot> mesDepots(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        Partenaire partenaire = acces.exigerLaFonction(contexte, FonctionDuPortail.DEPOT_DE_PIECES).partenaire();
        List<UUID> mandats = acces.sources().mandats().duPartenaire(contexte, partenaire.identifiant()).stream()
                .map(Mandat::identifiant).toList();
        return depots.desMandats(contexte, mandats).stream().map(depot -> vue(contexte, depot)).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_PIECES_DEPOSEES)
    public VueDepotsDuMandat duMandat(ContexteAutorisation contexte, String mandat) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        return file(contexte, acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS));
    }

    /** Le contenu en quarantaine, revérifié contre son empreinte, pour que l'équipe l'examine avant de décider. */
    @Journalise(ActeJournalise.TELECHARGER_UNE_PIECE_DEPOSEE)
    public PiecesPourLesPartenaires.Contenu telecharger(ContexteAutorisation contexte, String mandat, String depot) {
        PieceDeposeeParLePartenaire trouve = depotDuMandat(contexte, mandat, depot).depot();
        byte[] contenu = contenuIntact(contexte, trouve);
        return new PiecesPourLesPartenaires.Contenu(trouve.fichier().nom(), trouve.fichier().format().typeDuContenu(),
                contenu);
    }

    /**
     * Accepte la pièce et la verse au dossier, dans cette catégorie, si le type du partenaire l'admet (ADR-0141);
     * l'état de l'analyse est journalisé.
     */
    @Journalise(ActeJournalise.ACCEPTER_UNE_PIECE_DEPOSEE)
    public VueAcceptation accepter(ContexteAutorisation contexte, String mandat, String depot, UUID categorie) {
        DepotDuMandat lu = depotDuMandat(contexte, mandat, depot);
        PieceDeposeeParLePartenaire trouve = lu.depot();
        if (categorie == null) {
            throw new RegleMetierViolee("refus.application.partenaire.choisissez-categorie-verser-piece-dossier",
                    "Choisissez la catégorie où verser la pièce au dossier.");
        }
        acces.reglesDuMandat(contexte, lu.mandat()).exigerDeposable(new IdentifiantValeur(categorie));
        UUID piece = acces.nouvelIdentifiant();
        PieceDeposeeParLePartenaire acceptee = trouve.accepter(piece, categorie, contexte.identifiantUtilisateur(),
                acces.maintenant(contexte));
        reception.dossier().verser(contexte, acceptee, contenuIntact(contexte, trouve));
        depots.decider(acceptee);
        return new VueAcceptation(piece.toString(), trouve.analyse().etat().name(),
                file(contexte, lu.mandat()));
    }

    @Journalise(ActeJournalise.REFUSER_UNE_PIECE_DEPOSEE)
    public VueDepotsDuMandat refuser(ContexteAutorisation contexte, String mandat, String depot, String motif) {
        DepotDuMandat lu = depotDuMandat(contexte, mandat, depot);
        depots.decider(lu.depot().refuser(motif, contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        return file(contexte, lu.mandat());
    }

    /** Une pièce déposée et le mandat de l'équipe sur lequel elle l'a été. */
    private record DepotDuMandat(Mandat mandat, PieceDeposeeParLePartenaire depot) {
    }

    private DepotDuMandat depotDuMandat(ContexteAutorisation contexte, String mandat, String depot) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        return depots.depot(contexte, AccesAuxPartenaires.cle(depot, "Pièce déposée"))
                .filter(candidat -> candidat.mandat().equals(lu.identifiant()))
                .map(trouve -> new DepotDuMandat(lu, trouve))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.piece-deposee-introuvable",
                        "Pièce déposée introuvable : {{depot}}",
                        ParametreDeRefus.texte("depot", String.valueOf(depot))));
    }

    private byte[] contenuIntact(ContexteAutorisation contexte, PieceDeposeeParLePartenaire depot) {
        byte[] contenu = reception.dossier().contenuEnQuarantaine(contexte, depot);
        depot.exigerIntact(contenu);
        return contenu;
    }

    /** Les dépôts du mandat, et les seules catégories que le type du partenaire admet pour ses dépôts. */
    private VueDepotsDuMandat file(ContexteAutorisation contexte, Mandat mandat) {
        ReglesDuTypeDePartenaire regles = acces.reglesDuMandat(contexte, mandat);
        return new VueDepotsDuMandat(mandat.identifiant().toString(),
                depots.desMandats(contexte, List.of(mandat.identifiant())).stream()
                        .map(depot -> vue(contexte, depot)).toList(),
                reception.dossier().categories(contexte).stream().filter(categorie -> regles.pieceDeposable(
                        new IdentifiantValeur(UUID.fromString(categorie.identifiant())))).toList());
    }

    private VueDepot vue(ContexteAutorisation contexte, PieceDeposeeParLePartenaire depot) {
        Function<Instant, String> local = instant -> instant.atZone(acces.horloge(contexte).getZone())
                .toLocalDateTime().toString();
        Fichier fichier = depot.fichier();
        String etat = depot.decision().map(decision -> decision.acceptee() ? "ACCEPTEE" : "REFUSEE")
                .orElse("EN_QUARANTAINE");
        return new VueDepot(depot.identifiant().toString(), depot.mandat().toString(), fichier.titre(), fichier.nom(),
                fichier.format().typeDuContenu(), fichier.taille(), fichier.empreinte(), depot.analyse().etat().name(),
                depot.analyse().detail(), depot.depot().par(), local.apply(depot.depot().le()), etat,
                depot.decision().map(Decision::motif).orElse(null),
                depot.decision().map(Decision::par).orElse(null),
                depot.decision().map(decision -> local.apply(decision.le())).orElse(null));
    }
}
