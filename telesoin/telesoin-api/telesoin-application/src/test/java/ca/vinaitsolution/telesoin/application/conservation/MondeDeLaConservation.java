package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.EntrepotDeDocumentsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.donnees.PortesDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.MentionDArchivage;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ConditionsDeLArchive;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.EntrepotDesArchives;
import ca.vinaitsolution.telesoin.domain.conservation.FormatDuPaquetDArchive;
import ca.vinaitsolution.telesoin.domain.conservation.ProducteurDuPaquetDArchive;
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
import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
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
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.FilterOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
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
    public final List<Set<UUID>> gelesAuJournal = new ArrayList<>();
    public final List<InstructionDeDestruction> instructions = new ArrayList<>();
    public final Map<UUID, JournalDEffacement> effacements = new HashMap<>();
    public final Map<IdentifiantEtablissement, Etablissement> etablissements = new LinkedHashMap<>();
    public boolean effaceurEnPanne;
    /** Les dossiers archivés (ADR-0092). */
    public final List<DossierArchive> archives = new ArrayList<>();
    /** Le registre des usagers, que l'export du dossier lit. */
    public final DepotsEnMemoire.Usagers registre = new DepotsEnMemoire.Usagers();
    /** L'entrepôt des documents, où le paquet d'archive est rangé. */
    public final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    /** Les clés du destinataire enregistrées (ADR-0083). */
    public final List<CleEnregistree> cles = new ArrayList<>();
    /** L'export du dossier échoue, pour éprouver le rapport. */
    public boolean exportEnPanne;

    public final PortesDeLaConservation portes;
    public final DetruireLesDonnees destruction;
    public final GererLeCalendrierDeConservation calendrier;
    public final GererLesGelsDeConservation gelsDeConservation;
    public final EpurerSelonLeCalendrier epurer;
    public final ArchivageDesDossiers archivage;
    public final ConsulterLesArchives consulterLesArchives;
    public final DepotArchives depotArchives = new Archives();
    public final DepotClesDuDestinataire depotCles = new Cles();
    private final InterfacesEnMemoire.Chiffrement chiffrement = new InterfacesEnMemoire.Chiffrement();
    /** L'entrepôt des archives : celui des documents, chiffré au repos, comme l'adaptateur réel. */
    public final EntrepotDesArchives entrepotDesArchives = new EntrepotDesArchives() {
        @Override
        public void deposer(IdentifiantEtablissement etablissement, UUID usager, UUID paquet, byte[] octets) {
            entrepot.deposer(etablissement, new IdentifiantUsager(usager), paquet,
                    chiffrement.chiffrer(etablissement, octets));
        }

        @Override
        public byte[] lire(IdentifiantEtablissement etablissement, UUID usager, UUID paquet) {
            return chiffrement.dechiffrer(etablissement, entrepot.lire(etablissement, new IdentifiantUsager(usager),
                    paquet));
        }
    };

    /** Le paquet d'archive par l'export du dossier, au format ZIP, comme l'adaptateur réel. */
    public static ProducteurDuPaquetDArchive producteur(ExporterLeDossier export) {
        return (approbation, usager, conditions) -> {
            PaquetDuDossier paquet = export.archiver(approbation, new IdentifiantUsager(usager),
                    FormatDuDossierExporte.ARCHIVE, mention(conditions));
            return new ProducteurDuPaquetDArchive.PaquetEnClair(paquet.nomDeFichier(), paquet.octets(),
                    FormatDuPaquetDArchive.ARCHIVE);
        };
    }

    /** La mention que le manifeste inscrit, comme l'adaptateur réel la tire des conditions. */
    public static MentionDArchivage mention(ConditionsDeLArchive conditions) {
        return new MentionDArchivage(Optional.ofNullable(conditions.duree().mois()), conditions.conserverJusquAu(),
                conditions.lieu().name(), conditions.lieu().libelle(), conditions.destination(), conditions.enClair());
    }

    /** Réglages déclarés : 120 mois, à l'entrepôt de la plateforme. Un essai les change pour le défaut. */
    public static final ReglesDArchivage ARCHIVAGE_DECLARE = new ReglesDArchivage(Optional.of(120), false,
            Optional.of(LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME), Optional.empty());

    /** Les réglages d'archivage de l'établissement, tels que ses paramètres les disent. */
    public ReglesDArchivage reglesDArchivage = ARCHIVAGE_DECLARE;

    public MondeDeLaConservation() {
        Horodatage horodatage = new Horodatage(HORLOGE,
                () -> UUID.fromString("00000000-0000-4000-8000-%012d".formatted(compteur.incrementAndGet())),
                etablissement -> HORLOGE);
        portes = new PortesDeLaConservation(new Calendrier(), new Gels(), new Epurations(), new Faits(),
                etablissement -> etablissement.equals(ICI) ? List.copyOf(categories) : List.of(), horodatage,
                depotArchives, etablissement -> reglesDArchivage);
        destruction = new DetruireLesDonnees(new Etablissements(), new Contrats(),
                new PortesDeLaDestruction(new Registre(), new Effaceur(), new Comptes()), horodatage);
        calendrier = new GererLeCalendrierDeConservation(portes);
        gelsDeConservation = new GererLesGelsDeConservation(portes);
        archivage = new ArchivageDesDossiers(producteur(exportDuDossier()), new ArchivageDesDossiers.Scellement(
                depotCles, new Chiffreur()), new ArchivageDesDossiers.Rangement(entrepotDesArchives, depotArchives,
                portes.archivage()), horodatage);
        consulterLesArchives = new ConsulterLesArchives(depotArchives, (contexte, visees) -> registre
                .parIdentifiants(contexte, visees.stream().map(IdentifiantUsager::new).toList()).stream()
                .collect(java.util.stream.Collectors.toMap(usager -> usager.identifiant().valeur(), Usager::nomAffichage)),
                entrepotDesArchives);
        epurer = new EpurerSelonLeCalendrier(portes, new EpurerSelonLeCalendrier.Executants(destruction,
                new Epurateur(), archivage), new Etablissements());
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
        Instant inscription = jour.atTime(12, 0).atZone(HORLOGE.getZone()).toInstant();
        Usager inscrit = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                "Tremblay", "Rita", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE, inscription,
                "inscription");
        registre.enregistrer(inscrit);
        UUID usager = inscrit.identifiant().valeur();
        usagers.computeIfAbsent(ICI, cle -> new LinkedHashMap<>())
                .put(usager, new FaitsDeLUsager(usager, inscription, inscription, Optional.empty()));
        return usager;
    }

    /** L'export du dossier, sans source : le paquet nomme l'usager, et ses octets disent son format. */
    public ExporterLeDossier exportDuDossier() {
        List<ProducteurDuPaquetDuDossier> producteurs = java.util.Arrays.stream(FormatDuDossierExporte.values())
                .<ProducteurDuPaquetDuDossier>map(format -> new ProducteurDuPaquetDuDossier() {
                    @Override
                    public FormatDuDossierExporte format() {
                        return format;
                    }

                    @Override
                    public PaquetDuDossier produire(ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte dossier) {
                        if (exportEnPanne) {
                            throw new IllegalStateException("export en panne");
                        }
                        // ADR-0138 : la mention d'archivage, que le manifeste réel inscrit, suit l'en-tête du paquet.
                        byte[] octets = (format + ":" + dossier.entete().usager().identifiant().valeur()
                                + dossier.archivage().map(mention -> "\nconservationDeLArchive=" + mention.enClair()
                                + " [" + mention.lieu() + ", " + mention.dureeMois().map(mois -> mois + " mois")
                                .orElse("permanente") + "]").orElse("")).getBytes(StandardCharsets.UTF_8);
                        return new PaquetDuDossier("dossier-" + dossier.entete().usager().identifiant().valeur()
                                + ".zip", octets, ArchivageDesDossiers.sha256(octets));
                    }
                }).toList();
        return new ExporterLeDossier(new ConsulterLeDossierChronologique.Sources(List.of(), List.of()),
                new ConsulterLeDossierChronologique.Acces(registre, null, etablissement -> HORLOGE,
                        contexte -> module -> true), List.of(), producteurs);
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
        public long entreesDuJournalAvant(IdentifiantEtablissement etablissement, Instant avant, Set<UUID> geles) {
            gelesAuJournal.add(geles);
            return journal.stream().filter(entree -> entree.isBefore(avant)).count();
        }
    }

    private final class Epurateur implements EpurateurDuJournal {
        @Override
        public EpurationDuJournal epurer(EpurationApprouvee approbation, Instant avant, Set<UUID> geles) {
            gelesAuJournal.add(geles);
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

    private final class Archives implements DepotArchives {
        @Override
        public void archiver(DossierArchive archive) {
            if (de(archive.consignation().etablissement(), archive.usager()).isPresent()) {
                throw new RegleMetierViolee("Le dossier de cet usager est déjà archivé.");
            }
            archives.add(archive);
        }

        @Override
        public Optional<DossierArchive> de(IdentifiantEtablissement etablissement, UUID usager) {
            return de(etablissement).stream().filter(archive -> archive.usager().equals(usager)).findFirst();
        }

        @Override
        public List<DossierArchive> de(IdentifiantEtablissement etablissement) {
            return archives.stream().filter(archive -> archive.consignation().etablissement().equals(etablissement))
                    .toList();
        }

        @Override
        public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
            return de(etablissement, usager.valeur()).isPresent();
        }

        @Override
        public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
            return de(etablissement).stream().map(archive -> new IdentifiantUsager(archive.usager()))
                    .collect(java.util.stream.Collectors.toSet());
        }
    }

    private final class Cles implements DepotClesDuDestinataire {
        @Override
        public void enregistrer(CleEnregistree cle) {
            cles.add(cle);
        }

        @Override
        public Optional<CleEnregistree> enVigueur(IdentifiantEtablissement etablissement) {
            return cles.reversed().stream().filter(cle -> cle.etablissement().equals(etablissement)).findFirst();
        }
    }

    /** « Chiffre » en entourant le paquet de « PGP[ » et « ] » : assez pour voir qu'il est passé par lui. */
    private static final class Chiffreur implements ChiffreurDArchive {
        @Override
        public ArchiveChiffree ouvrir(ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire cle,
                                      ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet entete,
                                      OutputStream destination) {
            ecrire(destination, "PGP[");
            OutputStream flux = new FilterOutputStream(destination);
            return new ArchiveChiffree() {
                @Override
                public OutputStream flux() {
                    return flux;
                }

                @Override
                public ChiffrementDuPaquet terminer() {
                    ecrire(destination, "]");
                    return new ChiffrementDuPaquet(cle.empreinte(), new Empreinte("c".repeat(64)), 1);
                }
            };
        }

        private static void ecrire(OutputStream destination, String texte) {
            try {
                destination.write(texte.getBytes(StandardCharsets.UTF_8));
            } catch (IOException echec) {
                throw new UncheckedIOException(echec);
            }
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
