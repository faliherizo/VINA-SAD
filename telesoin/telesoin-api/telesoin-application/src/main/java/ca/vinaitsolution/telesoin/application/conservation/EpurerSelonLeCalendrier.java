package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.VueInstructionDeDestruction;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.IssueDeLEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration.Resultat;
import ca.vinaitsolution.telesoin.domain.conservation.Reperage;
import ca.vinaitsolution.telesoin.domain.conservation.SituationDeLEpuration;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Devis 16.19 (ADR-0036) — l'épuration selon le calendrier de conservation : repérer l'échu,
 * le proposer, le faire approuver par une autre personne, l'exécuter, en conserver le rapport.
 *
 * <p>L'ordonnanceur propose chaque jour; il ne détruit jamais. L'approbation exécute : chaque dossier
 * échu passe par le moteur de destruction ({@link DetruireLesDonnees#detruireSurApprobation}), qui le
 * consigne comme instruction et en tient le journal d'effacement; le journal d'utilisation s'épure par
 * le début de sa chaîne, sous ancrage. Ce qui a cessé d'être échu entre la proposition et
 * l'approbation — un gel posé, une règle allongée, un dossier déjà détruit — est épargné, et le
 * rapport dit pourquoi.
 *
 * <p>Les pièces jointes d'une catégorie documentaire (ADR-0091) s'effacent seules, par la destruction ciblée
 * du moteur ({@link DetruireLesDonnees#detruireDesPiecesSurApprobation}) : la liste des pièces est arrêtée à
 * l'exécution — déposées avant le plus proche des deux seuils, celui de la proposition et celui du calendrier
 * en vigueur —, et le rapport nomme chacune.
 *
 * <p>Un dossier que le calendrier dit « à archiver » (ADR-0092) n'est pas détruit : il est scellé dans son paquet
 * d'archive ({@link ArchivageDesDossiers}) et passe en lecture seule; le rapport nomme l'usager, le paquet et son
 * empreinte. Il est revérifié à l'approbation comme une destruction : gel posé, règle changée, dossier déjà
 * archivé ou détruit, et il est épargné.
 */
public class EpurerSelonLeCalendrier {

    static final String PROPOSER = "conservation.epurations.proposer";
    static final String APPROUVER = "conservation.epurations.approuver";
    static final String ORDONNANCEUR = "ordonnanceur";

    private final PortesDeLaConservation portes;
    private final DetruireLesDonnees destruction;
    private final EpurateurDuJournal epurateur;
    private final ArchivageDesDossiers archivage;
    private final DepotEtablissements etablissements;

    /** Ce qui exécute une épuration approuvée : détruire, épurer le journal, archiver. */
    public record Executants(DetruireLesDonnees destruction, EpurateurDuJournal epurateur,
                             ArchivageDesDossiers archivage) {
    }

    public EpurerSelonLeCalendrier(PortesDeLaConservation portes, Executants executants,
                                   DepotEtablissements etablissements) {
        this.portes = portes;
        this.destruction = executants.destruction();
        this.epurateur = executants.epurateur();
        this.archivage = executants.archivage();
        this.etablissements = etablissements;
    }

    public record VueResume(UUID identifiant, String proposeePar, Instant proposeeA, int elements, String situation,
                            String situationEnClair, String decideePar, Instant decideeA, long detruits,
                            long archives, long epargnes, long echecs) {
    }

    /**
     * @param categorieDePiece catégorie de pièce jointe visée, pour les pièces jointes seulement
     * @param aLEcheance       {@code DETRUIRE} ou {@code ARCHIVER} (ADR-0092)
     */
    public record VueElement(int rang, String objet, String objetEnClair, UUID usager, LocalDate echeance,
                             long volume, String fondement, UUID categorieDePiece, String aLEcheance,
                             String aLEcheanceEnClair) {
    }

    public record VueDecision(boolean approuvee, String par, Instant a, String motif) {
    }

    /**
     * @param effaces éléments effacés un à un — les pièces jointes, par leur identifiant (ADR-0091)
     * @param paquet  le paquet d'archive d'un dossier archivé (ADR-0092), {@code null} sinon
     */
    public record VueResultat(int rang, String issue, String issueEnClair, String detail, UUID instruction,
                              Long volume, List<UUID> effaces, VuePaquet paquet) {
    }

    /** Le paquet d'archive scellé : de quoi le relire et en vérifier l'empreinte. */
    public record VuePaquet(UUID identifiant, String nomDuFichier, String format, long taille, String empreinte,
                            boolean chiffre) {
    }

    public record VueRapport(String executeePar, Instant debut, Instant fin, long detruits, long archives,
                             long epargnes, long echecs, List<VueResultat> resultats) {
    }

    public record VueEpuration(UUID identifiant, String proposeePar, Instant proposeeA, String situation,
                               String situationEnClair, List<VueElement> elements, VueDecision decision,
                               VueRapport rapport) {
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CONSERVATION)
    public List<VueResume> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission(GererLeCalendrierDeConservation.CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        return portes.epurations().de(etablissement).stream().map(proposition -> resume(proposition,
                portes.epurations().rapport(etablissement, proposition.consignation().identifiant()))).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CONSERVATION)
    public VueEpuration consulter(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission(GererLeCalendrierDeConservation.CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        return vue(proposition(contexte.etablissement(), identifiant));
    }

    @Journalise(ActeJournalise.PROPOSER_UNE_EPURATION)
    public VueEpuration proposer(ContexteAutorisation contexte) {
        contexte.exigerPermission(PROPOSER, Role.ROLE_TS_ADMINISTRATION);
        return vue(proposerPour(contexte.etablissement(), contexte.identifiantUtilisateur()));
    }

    /**
     * Épuration planifiée : propose ce qui est échu dans chaque établissement actif qui n'a pas déjà une
     * proposition en attente. Rien n'est détruit ici.
     *
     * @return le nombre de propositions faites
     */
    public int proposerPourLOrdonnanceur() {
        int proposees = 0;
        for (Etablissement etablissement : etablissements.tous()) {
            if (etablissement.etat() != EtatDuTenant.ACTIF || enAttente(etablissement.identifiant()).isPresent()) {
                continue;
            }
            try {
                proposerPour(etablissement.identifiant(), ORDONNANCEUR);
                proposees++;
            } catch (RegleMetierViolee rienDEchu) {
                // Rien d'échu ce jour-là dans cet établissement : il n'y a rien à proposer.
            }
        }
        return proposees;
    }

    @Journalise(ActeJournalise.APPROUVER_UNE_EPURATION)
    public VueEpuration approuver(ContexteAutorisation contexte, UUID identifiant, String motif) {
        contexte.exigerPermission(APPROUVER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        Instant debut = portes.horodatage().maintenant();
        EpurationApprouvee approbation = proposition(etablissement, identifiant)
                .approuver(contexte.identifiantUtilisateur(), debut, Optional.ofNullable(motif));
        // La décision est inscrite avant toute destruction : la base n'ouvre l'épuration du journal
        // qu'à une proposition approuvée, et le rapport s'y rattache.
        portes.epurations().decider(approbation.proposition());
        Reperage actuel = portes.reperer(etablissement);
        ZoneId zone = portes.horlogeDe(etablissement).getZone();
        List<Resultat> resultats = new ArrayList<>();
        List<ElementDEpuration> elements = approbation.proposition().elements();
        for (int rang = 1; rang <= elements.size(); rang++) {
            resultats.add(executer(approbation, rang, elements.get(rang - 1), actuel, zone));
        }
        portes.epurations().consigner(new RapportDEpuration(identifiant, etablissement,
                contexte.identifiantUtilisateur(), debut, portes.horodatage().maintenant(), resultats));
        return vue(proposition(etablissement, identifiant));
    }

    @Journalise(ActeJournalise.REFUSER_UNE_EPURATION)
    public VueEpuration refuser(ContexteAutorisation contexte, UUID identifiant, String motif) {
        contexte.exigerPermission(APPROUVER, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        portes.epurations().decider(proposition(etablissement, identifiant)
                .refuser(contexte.identifiantUtilisateur(), portes.horodatage().maintenant(), motif));
        return vue(proposition(etablissement, identifiant));
    }

    private PropositionDEpuration proposerPour(IdentifiantEtablissement etablissement, String par) {
        if (enAttente(etablissement).isPresent()) {
            throw new RegleMetierViolee("refus.application.conservation.proposition-epuration-attend-deja-decision-approuvez-refusez",
                    "Une proposition d'épuration attend déjà une décision : approuvez-la ou "
                    + "refusez-la avant d'en proposer une autre.");
        }
        Reperage reperage = portes.reperer(etablissement);
        ZoneId zone = portes.horlogeDe(etablissement).getZone();
        List<ElementDEpuration> elements = new ArrayList<>(reperage.dossiers());
        elements.addAll(reperage.pieces());
        reperage.journal().ifPresent(seuil -> {
            long entrees = portes.faits().entreesDuJournalAvant(etablissement,
                    seuil.avant().atStartOfDay(zone).toInstant(), seuil.geles());
            if (entrees > 0) {
                elements.add(ElementDEpuration.journal(seuil.avant(), entrees, seuil.fondement()));
            }
        });
        if (elements.isEmpty()) {
            String raisons = String.join(" ", reperage.raisons()).strip();
            throw new RegleMetierViolee("refus.application.conservation.rien-echu-au-calendrier",
                    "Rien n'est échu au calendrier de conservation : aucune épuration à proposer.{{raisons}}",
                    ParametreDeRefus.texte("raisons", raisons.isEmpty() ? "" : " " + raisons));
        }
        PropositionDEpuration proposition = PropositionDEpuration.proposer(new Consignation(
                portes.horodatage().nouvelIdentifiant(), etablissement, par, portes.horodatage().maintenant()), elements);
        portes.epurations().proposer(proposition);
        return proposition;
    }

    private Resultat executer(EpurationApprouvee approbation, int rang, ElementDEpuration element, Reperage actuel,
                              ZoneId zone) {
        try {
            return switch (element.objet()) {
                case DOSSIER_DE_L_USAGER -> element.aLEcheance() == ActionALEcheance.ARCHIVER
                        ? archiverLeDossier(approbation, rang, element.usager().orElseThrow(), actuel)
                        : detruireLeDossier(approbation, rang, element.usager().orElseThrow(), actuel);
                case JOURNAL_D_UTILISATION -> epurerLeJournal(approbation, rang, element, actuel, zone);
                case PIECES_JOINTES -> effacerLesPieces(approbation, rang, element, actuel, zone);
            };
        } catch (RegleMetierViolee | RessourceIntrouvable refus) {
            return Resultat.echec(rang, refus.getMessage());
        } catch (RuntimeException panne) {
            // Le message d'une panne technique n'a pas sa place au rapport remis à l'établissement :
            // l'effacement s'est annulé en entier (une transaction), ce qui suffit à en dire l'issue.
            return Resultat.echec(rang, "L'effacement de cet élément a échoué et s'est annulé : rien n'en a été "
                    + "détruit. Relancez une proposition pour le reprendre.");
        }
    }

    private Resultat detruireLeDossier(EpurationApprouvee approbation, int rang, UUID usager, Reperage actuel) {
        if (!actuel.dossierEchu(usager)) {
            return Resultat.epargne(rang, pourquoiEpargne(approbation.etablissement(), usager));
        }
        VueInstructionDeDestruction detruit = destruction.detruireSurApprobation(approbation, usager);
        return Resultat.detruit(rang, "Dossier détruit par le moteur de destruction; le journal d'effacement de "
                + "l'instruction en détaille les tables, les lignes et les empreintes.",
                Optional.of(detruit.identifiant()), detruit.execution().lignesEffacees());
    }

    private Resultat archiverLeDossier(EpurationApprouvee approbation, int rang, UUID usager, Reperage actuel) {
        if (!actuel.dossierEchu(usager, ActionALEcheance.ARCHIVER)) {
            return Resultat.epargne(rang, pourquoiPasArchive(approbation.etablissement(), usager));
        }
        DossierArchive archive = archivage.archiver(approbation, rang, usager);
        PaquetScelle paquet = archive.paquet();
        return Resultat.archive(rang, "Dossier de l'usager %s archivé (conservation semi-active), en lecture seule; "
                .formatted(usager) + "paquet %s « %s », %s, empreinte SHA-256 %s.".formatted(paquet.identifiant(),
                paquet.nomDuFichier(), paquet.chiffrePour().map(cle -> "chiffré pour la clé " + cle)
                        .orElse("non chiffré (aucune clé du destinataire)"), paquet.empreinte())
                + archive.conditions().map(conditions -> " " + conditions.enClair() + ".").orElse(""), paquet);
    }

    private String pourquoiPasArchive(IdentifiantEtablissement etablissement, UUID usager) {
        if (portes.archives().estArchive(etablissement, new IdentifiantUsager(usager))) {
            return "Le dossier est déjà archivé : il est en conservation semi-active.";
        }
        return pourquoiEpargne(etablissement, usager);
    }

    private String pourquoiEpargne(IdentifiantEtablissement etablissement, UUID usager) {
        if (portes.gels().de(etablissement).stream().anyMatch(gel -> gel.suspendLUsager(usager))) {
            return "Un gel a été posé sur cet usager depuis la proposition : son dossier est conservé.";
        }
        if (!portes.faits().usagerPresent(etablissement, usager)) {
            return "Le dossier n'existe plus : il a été détruit depuis la proposition.";
        }
        return "Le dossier n'est plus échu pour ce sort au calendrier en vigueur (règle modifiée, gel de catégorie, "
                + "activité nouvelle, ou pièce jointe que la règle de sa catégorie conserve encore) : il est conservé.";
    }

    private Resultat effacerLesPieces(EpurationApprouvee approbation, int rang, ElementDEpuration element,
                                      Reperage actuel, ZoneId zone) {
        UUID usager = element.usager().orElseThrow();
        IdentifiantValeur categorie = element.categorieDePiece().orElseThrow();
        Optional<ElementDEpuration> enVigueur = actuel.piecesEchues(usager, categorie);
        if (enVigueur.isEmpty()) {
            return Resultat.epargne(rang, pourquoiPiecesEpargnees(approbation.etablissement(), usager));
        }
        LocalDate seuil = enVigueur.get().echeance().isBefore(element.echeance()) ? enVigueur.get().echeance()
                : element.echeance();
        Set<UUID> pieces = portes.faits().piecesJointes(approbation.etablissement()).stream()
                .filter(piece -> piece.usager().equals(usager) && piece.categorie().equals(categorie)
                        && piece.deposeeAvant(seuil, zone))
                .map(FaitsDUnePiece::piece).collect(Collectors.toCollection(TreeSet::new));
        if (pieces.isEmpty()) {
            return Resultat.epargne(rang, "Aucune pièce de cette catégorie n'est plus échue au dossier : elles ont été "
                    + "effacées depuis la proposition, ou le seuil en vigueur est plus ancien.");
        }
        VueInstructionDeDestruction effacees = destruction.detruireDesPiecesSurApprobation(approbation, usager, pieces);
        return Resultat.piecesEffacees(rang, "%d pièce(s) jointe(s) déposée(s) avant le %s effacée(s), et elles seules; "
                .formatted(pieces.size(), seuil) + "le journal d'effacement de l'instruction en détaille les tables, "
                + "les lignes et les empreintes.", effacees.identifiant(), effacees.execution().lignesEffacees(),
                List.copyOf(pieces));
    }

    private String pourquoiPiecesEpargnees(IdentifiantEtablissement etablissement, UUID usager) {
        if (portes.gels().de(etablissement).stream().anyMatch(gel -> gel.suspendLUsager(usager))) {
            return "Un gel a été posé sur cet usager depuis la proposition : ses pièces jointes sont conservées.";
        }
        return "Ces pièces jointes ne sont plus échues au calendrier en vigueur (règle modifiée, gel de catégorie, "
                + "pièces déjà effacées) : elles sont conservées.";
    }

    private Resultat epurerLeJournal(EpurationApprouvee approbation, int rang, ElementDEpuration element,
                                     Reperage actuel, ZoneId zone) {
        if (actuel.journal().isEmpty()) {
            return Resultat.epargne(rang, ("L'épuration du journal n'est plus admise au calendrier en vigueur. "
                    + String.join(" ", actuel.raisons())).strip());
        }
        LocalDate approuve = element.echeance();
        LocalDate enVigueur = actuel.journal().get().avant();
        LocalDate seuil = enVigueur.isBefore(approuve) ? enVigueur : approuve;
        EpurateurDuJournal.EpurationDuJournal faite = epurateur.epurer(approbation,
                seuil.atStartOfDay(zone).toInstant(), actuel.journal().get().geles());
        String retenue = actuel.journal().get().geles().isEmpty() ? ""
                : " Gel actif : l'épuration s'est arrêtée à la première entrée qui désigne un usager gelé.";
        return Resultat.detruit(rang, "Entrées antérieures au %s retirées; la chaîne se vérifie depuis le rang %d.%s"
                .formatted(seuil, faite.ancre().rang(), retenue), Optional.empty(), faite.entrees());
    }

    private Optional<PropositionDEpuration> enAttente(IdentifiantEtablissement etablissement) {
        return portes.epurations().de(etablissement).stream()
                .filter(proposition -> proposition.situation() == SituationDeLEpuration.EN_ATTENTE).findFirst();
    }

    private PropositionDEpuration proposition(IdentifiantEtablissement etablissement, UUID identifiant) {
        return portes.epurations().proposition(etablissement, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.conservation.aucune-proposition-epuration-etablissement",
                        "Aucune proposition d'épuration « {{identifiant}} » dans cet établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    private VueEpuration vue(PropositionDEpuration proposition) {
        IdentifiantEtablissement etablissement = proposition.consignation().etablissement();
        UUID identifiant = proposition.consignation().identifiant();
        List<ElementDEpuration> elements = proposition.elements();
        List<VueElement> vues = new ArrayList<>();
        for (int rang = 1; rang <= elements.size(); rang++) {
            ElementDEpuration element = elements.get(rang - 1);
            vues.add(new VueElement(rang, element.objet().name(), element.objet().libelle(),
                    element.usager().orElse(null), element.echeance(), element.volume(), element.fondement(),
                    element.categorieDePiece().map(IdentifiantValeur::valeur).orElse(null),
                    element.aLEcheance().name(), element.aLEcheance().libelle()));
        }
        return new VueEpuration(identifiant, proposition.consignation().par(), proposition.consignation().a(),
                proposition.situation().name(), proposition.situation().libelle(), vues,
                proposition.decision().map(decision -> new VueDecision(decision.approuvee(), decision.par(),
                        decision.a(), decision.motif().orElse(null))).orElse(null),
                portes.epurations().rapport(etablissement, identifiant).map(EpurerSelonLeCalendrier::vueDuRapport).orElse(null));
    }

    private static VueRapport vueDuRapport(RapportDEpuration rapport) {
        return new VueRapport(rapport.executeePar(), rapport.debut(), rapport.fin(),
                rapport.compter(IssueDeLEpuration.DETRUIT), rapport.compter(IssueDeLEpuration.ARCHIVE),
                rapport.compter(IssueDeLEpuration.EPARGNE), rapport.compter(IssueDeLEpuration.ECHEC),
                rapport.resultats().stream().map(resultat -> new VueResultat(resultat.rang(), resultat.issue().name(),
                        resultat.issue().libelle(), resultat.detail(), resultat.instruction().orElse(null),
                        resultat.volume().orElse(null), resultat.effaces(),
                        resultat.paquet().map(EpurerSelonLeCalendrier::vueDuPaquet).orElse(null))).toList());
    }

    private static VuePaquet vueDuPaquet(PaquetScelle paquet) {
        return new VuePaquet(paquet.identifiant(), paquet.nomDuFichier(), paquet.format(), paquet.taille(),
                paquet.empreinte(), paquet.estChiffre());
    }

    private static VueResume resume(PropositionDEpuration proposition, Optional<RapportDEpuration> rapport) {
        return new VueResume(proposition.consignation().identifiant(), proposition.consignation().par(),
                proposition.consignation().a(), proposition.elements().size(), proposition.situation().name(),
                proposition.situation().libelle(),
                proposition.decision().map(decision -> decision.par()).orElse(null),
                proposition.decision().map(decision -> decision.a()).orElse(null),
                rapport.map(fait -> fait.compter(IssueDeLEpuration.DETRUIT)).orElse(0L),
                rapport.map(fait -> fait.compter(IssueDeLEpuration.ARCHIVE)).orElse(0L),
                rapport.map(fait -> fait.compter(IssueDeLEpuration.EPARGNE)).orElse(0L),
                rapport.map(fait -> fait.compter(IssueDeLEpuration.ECHEC)).orElse(0L));
    }
}
