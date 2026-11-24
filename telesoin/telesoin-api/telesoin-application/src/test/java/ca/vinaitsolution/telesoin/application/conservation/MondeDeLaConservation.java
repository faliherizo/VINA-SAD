package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.donnees.PortesDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Un établissement de la conservation en mémoire, fidèle aux contrats des ports : registres en ajout
 * seul, moteur de destruction réel ({@link DetruireLesDonnees}) branché sur un effaceur qui retire
 * l'usager des faits, journal épuré par son début. Partagé par les essais et les scénarios BDD de
 * l'application.
 */
public final class MondeDeLaConservation {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final IdentifiantEtablissement AILLEURS = IdentifiantEtablissement.abitibiTemiscamingue();
    public static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-19T15:00:00Z"), ZoneId.of("America/Toronto"));
    public static final CategorieDeConservation DOSSIER = new CategorieDeConservation(
            new IdentifiantValeur(UUID.fromString("00000000-0000-4000-8000-0000000000d1")), "Dossier de l'usager", true,
            Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER));
    public static final CategorieDeConservation JOURNAL = new CategorieDeConservation(
            new IdentifiantValeur(UUID.fromString("00000000-0000-4000-8000-0000000000d2")), "Journal d'utilisation", true,
            Optional.of(ObjetConserve.JOURNAL_D_UTILISATION));

    /** La catégorie de pièce jointe « Photo clinique » de l'établissement (ADR-0061). */
    public static final IdentifiantValeur PHOTO_CLINIQUE =
            new IdentifiantValeur(UUID.fromString("00000000-0000-4000-8000-0000000000f1"));
    /** Une catégorie de conservation des pièces jointes « Photo clinique » (ADR-0091). */
    public static final CategorieDeConservation PHOTOS = new CategorieDeConservation(
            new IdentifiantValeur(UUID.fromString("00000000-0000-4000-8000-0000000000d3")), "Photos cliniques", true,
            Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of("PHOTO_CLINIQUE"));

    private final AtomicInteger compteur = new AtomicInteger();
    /** Les catégories de conservation de l'établissement ICI; un essai y ajoute {@link #PHOTOS}. */
    public final List<CategorieDeConservation> categories = new ArrayList<>(List.of(DOSSIER, JOURNAL));
    /** Les pièces jointes des usagers de l'établissement ICI. */
    public final List<FaitsDUnePiece> pieces = new ArrayList<>();
    public final List<RegleDeConservation> regles = new ArrayList<>();
    public final Map<UUID, GelDeConservation> gels = new LinkedHashMap<>();
    public final List<PropositionDEpuration> propositions = new ArrayList<>();
    public final Map<UUID, RapportDEpuration> rapports = new HashMap<>();
    public final Map<IdentifiantEtablissement, Map<UUID, FaitsDeLUsager>> usagers = new HashMap<>();
    public final List<Instant> journal = new ArrayList<>();
    public final List<InstructionDeDestruction> instructions = new ArrayList<>();
    public final Map<UUID, JournalDEffacement> effacements = new HashMap<>();
    public final Map<IdentifiantEtablissement, Etablissement> etablissements = new LinkedHashMap<>();
    public boolean effaceurEnPanne;

    public final PortesDeLaConservation portes;
    public final DetruireLesDonnees destruction;
    public final GererLeCalendrierDeConservation calendrier;
    public final GererLesGelsDeConservation gelsDeConservation;
    public final EpurerSelonLeCalendrier epurer;

    public MondeDeLaConservation() {
        Horodatage horodatage = new Horodatage(HORLOGE,
                () -> UUID.fromString("00000000-0000-4000-8000-%012d".formatted(compteur.incrementAndGet())),
                etablissement -> HORLOGE);
        portes = new PortesDeLaConservation(new Calendrier(), new Gels(), new Epurations(), new Faits(),
                etablissement -> etablissement.equals(ICI) ? List.copyOf(categories) : List.of(), horodatage);
        destruction = new DetruireLesDonnees(new Etablissements(), new Contrats(),
                new PortesDeLaDestruction(new Registre(), new Effaceur(), new Comptes()), horodatage);
        calendrier = new GererLeCalendrierDeConservation(portes);
        gelsDeConservation = new GererLesGelsDeConservation(portes);
        epurer = new EpurerSelonLeCalendrier(portes, destruction, new Epurateur(), new Etablissements());
        etablissements.put(ICI, new Etablissement(ICI, "Capitale-Nationale", EtatDuTenant.ACTIF,
                Instant.parse("2020-01-01T00:00:00Z"), "exploitation"));
        etablissements.put(AILLEURS, new Etablissement(AILLEURS, "Abitibi", EtatDuTenant.CLOTURE,
                Instant.parse("2020-01-01T00:00:00Z"), "exploitation"));
    }

    public static ContexteAutorisation administration(String qui) {
        return new ContexteAutorisation(qui, ICI, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    public static ContexteAutorisation intervenante() {
        return new ContexteAutorisation("intervenante", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    /** Un usager de l'établissement, inscrit ce jour-là (midi au fuseau de l'établissement). */
    public UUID inscrire(LocalDate jour) {
        UUID usager = UUID.randomUUID();
        Instant inscription = jour.atTime(12, 0).atZone(HORLOGE.getZone()).toInstant();
        usagers.computeIfAbsent(ICI, cle -> new LinkedHashMap<>())
                .put(usager, new FaitsDeLUsager(usager, inscription, inscription, Optional.empty()));
        return usager;
    }

    /** Une photo clinique jointe au dossier de l'usager ce jour-là (midi au fuseau de l'établissement). */
    public UUID joindre(UUID usager, LocalDate jour) {
        UUID piece = UUID.randomUUID();
        pieces.add(new FaitsDUnePiece(piece, usager, PHOTO_CLINIQUE, "PHOTO_CLINIQUE",
                jour.atTime(12, 0).atZone(HORLOGE.getZone()).toInstant()));
        return piece;
    }

    public boolean present(UUID usager) {
        return usagers.getOrDefault(ICI, Map.of()).containsKey(usager);
    }

    private final class Calendrier implements DepotCalendrierDeConservation {
        @Override
        public void ajouter(RegleDeConservation regle) {
            regles.add(regle);
        }

        @Override
        public List<RegleDeConservation> de(IdentifiantEtablissement etablissement) {
            return regles.stream().filter(regle -> regle.consignation().etablissement().equals(etablissement)).toList();
        }
    }

    private final class Gels implements DepotGelsDeConservation {
        @Override
        public void poser(GelDeConservation gel) {
            gels.put(gel.identifiant(), gel);
        }

        @Override
        public void lever(GelDeConservation leve) {
            if (!gels.get(leve.identifiant()).estActif()) {
                throw new RegleMetierViolee("Ce gel vient d'être levé par une autre personne.");
            }
            gels.put(leve.identifiant(), leve);
        }

        @Override
        public List<GelDeConservation> de(IdentifiantEtablissement etablissement) {
            return gels.values().stream().filter(gel -> gel.etablissement().equals(etablissement)).toList().reversed();
        }

        @Override
        public Optional<GelDeConservation> gel(IdentifiantEtablissement etablissement, UUID identifiant) {
            return Optional.ofNullable(gels.get(identifiant)).filter(gel -> gel.etablissement().equals(etablissement));
        }
    }

    private final class Epurations implements DepotEpurations {
        @Override
        public void proposer(PropositionDEpuration proposition) {
            propositions.add(proposition);
        }

        @Override
        public void decider(PropositionDEpuration decidee) {
            for (int rang = 0; rang < propositions.size(); rang++) {
                if (propositions.get(rang).consignation().identifiant().equals(decidee.consignation().identifiant())) {
                    if (propositions.get(rang).decision().isPresent()) {
                        throw new RegleMetierViolee("Cette proposition vient d'être décidée par une autre personne.");
                    }
                    propositions.set(rang, decidee);
                }
            }
        }

        @Override
        public void consigner(RapportDEpuration rapport) {
            rapports.put(rapport.proposition(), rapport);
        }

        @Override
        public List<PropositionDEpuration> de(IdentifiantEtablissement etablissement) {
            return propositions.stream().filter(p -> p.consignation().etablissement().equals(etablissement))
                    .sorted(Comparator.comparing((PropositionDEpuration p) -> p.consignation().a()).reversed()).toList();
        }

        @Override
        public Optional<PropositionDEpuration> proposition(IdentifiantEtablissement etablissement, UUID identifiant) {
            return de(etablissement).stream().filter(p -> p.consignation().identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public Optional<RapportDEpuration> rapport(IdentifiantEtablissement etablissement, UUID proposition) {
            return Optional.ofNullable(rapports.get(proposition)).filter(r -> r.etablissement().equals(etablissement));
        }
    }

    private final class Faits implements FaitsDeConservation {
        @Override
        public List<FaitsDeLUsager> usagers(IdentifiantEtablissement etablissement) {
            return List.copyOf(usagers.getOrDefault(etablissement, Map.of()).values());
        }

        @Override
        public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
            return usagers.getOrDefault(etablissement, Map.of()).containsKey(usager);
        }

        @Override
        public List<FaitsDUnePiece> piecesJointes(IdentifiantEtablissement etablissement) {
            return etablissement.equals(ICI) ? List.copyOf(pieces) : List.of();
        }

        @Override
        public long entreesDuJournalAvant(IdentifiantEtablissement etablissement, Instant avant) {
            return journal.stream().filter(entree -> entree.isBefore(avant)).count();
        }
    }

    private final class Epurateur implements EpurateurDuJournal {
        @Override
        public EpurationDuJournal epurer(EpurationApprouvee approbation, Instant avant) {
            long retirees = journal.stream().filter(entree -> entree.isBefore(avant)).count();
            journal.removeIf(entree -> entree.isBefore(avant));
            return new EpurationDuJournal(retirees, new TeteDeChaine(retirees, Empreinte.origine()));
        }
    }

    private final class Etablissements implements DepotEtablissements {
        @Override
        public List<Etablissement> tous() {
            return List.copyOf(etablissements.values());
        }

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return Optional.ofNullable(etablissements.get(identifiant));
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            etablissements.put(etablissement.identifiant(), etablissement);
        }
    }

    private static final class Contrats implements DepotContrats {
        @Override
        public Optional<ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence> de(IdentifiantEtablissement e) {
            return Optional.empty();
        }

        @Override
        public void enregistrer(ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence contrat) {
            throw new UnsupportedOperationException("Aucun contrat dans ces essais.");
        }
    }

    private final class Registre implements DepotDestructions {
        @Override
        public void consigner(InstructionDeDestruction instruction) {
            instructions.add(instruction);
        }

        @Override
        public void inscrire(JournalDEffacement journalDEffacement) {
            effacements.put(journalDEffacement.instruction().consignation().identifiant(), journalDEffacement);
        }

        @Override
        public List<InstructionDeDestruction> de(IdentifiantEtablissement etablissement) {
            return instructions.stream().filter(i -> i.consignation().etablissement().equals(etablissement)).toList();
        }

        @Override
        public List<InstructionDeDestruction> toutes() {
            return List.copyOf(instructions);
        }

        @Override
        public Optional<InstructionDeDestruction> instruction(IdentifiantEtablissement etablissement, UUID identifiant) {
            return de(etablissement).stream().filter(i -> i.consignation().identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public Optional<JournalDEffacement> journal(InstructionDeDestruction instruction) {
            return Optional.ofNullable(effacements.get(instruction.consignation().identifiant()));
        }
    }

    private final class Effaceur implements EffaceurDeDonnees {
        @Override
        public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
            return usagers.getOrDefault(etablissement, Map.of()).containsKey(usager);
        }

        @Override
        public JournalDEffacement effacer(InstructionDeDestruction instruction,
                                          Function<Effacement, JournalDEffacement> consigner) {
            if (effaceurEnPanne) {
                throw new IllegalStateException("connexion perdue");
            }
            UUID usager = instruction.termes().cible().usager().orElseThrow();
            if (instruction.termes().cible().portee() == PorteeDeLaDestruction.PIECES_JOINTES) {
                Set<UUID> visees = instruction.termes().cible().pieces();
                long avant = pieces.size();
                pieces.removeIf(piece -> visees.contains(piece.piece()));
                return consigner.apply(new Effacement(List.of(new OperationDEffacement("piece_jointe",
                        avant - pieces.size(), new Empreinte("a".repeat(64)), 0)), List.of(), HORLOGE.instant(),
                        HORLOGE.instant()));
            }
            usagers.get(instruction.consignation().etablissement()).remove(usager);
            pieces.removeIf(piece -> piece.usager().equals(usager));
            return consigner.apply(new Effacement(List.of(new OperationDEffacement("usager", 1,
                    new Empreinte("e".repeat(64)), 0), new OperationDEffacement("mesure", 4, new Empreinte("f".repeat(64)), 0)),
                    List.of(new Conservation("journal_utilisation", "chaîne")), HORLOGE.instant(), HORLOGE.instant()));
        }
    }

    private final class Comptes implements ComptesSubsistants {
        @Override
        public boolean subsiste(String identite, IdentifiantEtablissement etablissement) {
            return false;
        }

        @Override
        public boolean auMoinsUnDans(IdentifiantEtablissement etablissement) {
            return false;
        }
    }
}
