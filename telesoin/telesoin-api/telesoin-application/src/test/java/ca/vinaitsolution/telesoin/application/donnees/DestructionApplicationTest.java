package ca.vinaitsolution.telesoin.application.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.AttestationDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.EffacementDesContenus;
import ca.vinaitsolution.telesoin.domain.donnees.EffacementIncomplet;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.SituationDeLInstruction;
import ca.vinaitsolution.telesoin.domain.donnees.SortDesSessions;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S06, FONC-S07 — l'exploitation consigne l'instruction de l'organisme, l'exécute une fois, en
 * inscrit le journal d'effacement dans la même unité, et en produit l'attestation; l'établissement
 * consulte les siennes, et elles seules.
 */
@DisplayName("Destruction des renseignements, cas d'utilisation (FONC-S06, FONC-S07)")
class DestructionApplicationTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final UUID USAGER = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitation", CAPITALE, Set.of(),
            Set.of(Role.ROLE_TS_SUPER_ADMIN));

    /** Le fuseau de l'Abitibi, que fixe chaque essai (DYN-05); les autres établissements sont à Toronto. */
    private ZoneId fuseauDeLAbitibi = HORLOGE.getZone();
    private final AtomicInteger compteur = new AtomicInteger();
    private final Horodatage horodatage = new Horodatage(HORLOGE,
            () -> UUID.fromString("00000000-0000-4000-8000-%012d".formatted(compteur.incrementAndGet())),
            this::horlogeDe);
    private final EtablissementsEnMemoire etablissements = new EtablissementsEnMemoire();
    private final ContratsEnMemoire contrats = new ContratsEnMemoire();
    private final RegistreEnMemoire registre = new RegistreEnMemoire();
    private final EffaceurDEssai effaceur = new EffaceurDEssai(registre);
    private final ComptesDEssai comptes = new ComptesDEssai(registre);
    /** Établissements dont la clé a été effacée cryptographiquement, et par qui (ADR-0060). */
    private final List<String> effacementsCryptographiques = new ArrayList<>();
    /** Contenus hors de la base effacés, par cible (ADR-0061). */
    private final List<String> contenusEffaces = new ArrayList<>();
    private final PortesDeLaDestruction portes = new PortesDeLaDestruction(registre, effaceur, comptes,
            new PortesDeLaDestruction.Hors(new EffacementDesContenus() {
                @Override
                public int effacerLUsager(IdentifiantEtablissement etablissement,
                                          ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager usager) {
                    contenusEffaces.add(etablissement.code() + "/" + usager);
                    return 1;
                }

                @Override
                public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
                    contenusEffaces.add(etablissement.code() + "/*");
                    return 2;
                }

                @Override
                public int effacerDesPieces(IdentifiantEtablissement etablissement,
                                            ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager usager,
                                            Set<UUID> pieces) {
                    contenusEffaces.add(etablissement.code() + "/" + usager + "/" + pieces.size() + " pièce(s)");
                    return pieces.size();
                }
            }, (etablissement, executant) -> effacementsCryptographiques.add(etablissement.code() + "/" + executant)));
    private final DetruireLesDonnees detruire = new DetruireLesDonnees(etablissements, contrats, portes, horodatage);
    private final ConsulterLesDestructions consulter = new ConsulterLesDestructions(etablissements, portes, horodatage);

    DestructionApplicationTest() {
        etablissements.enregistrer(new Etablissement(CAPITALE, "Capitale-Nationale", EtatDuTenant.ACTIF,
                Instant.parse("2026-01-01T00:00:00Z"), "exploitation"));
        etablissements.enregistrer(new Etablissement(ABITIBI, "Abitibi", EtatDuTenant.CLOTURE,
                Instant.parse("2026-01-01T00:00:00Z"), "exploitation"));
        effaceur.usagers.put(CAPITALE, Set.of(USAGER));
    }

    private Clock horlogeDe(IdentifiantEtablissement etablissement) {
        return etablissement.equals(ABITIBI) ? HORLOGE.withZone(fuseauDeLAbitibi) : HORLOGE;
    }

    private static ContexteAutorisation administration(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin." + etablissement.code(), etablissement, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private static DemandeDInstruction surUsager(UUID usager) {
        return new DemandeDInstruction(PorteeDeLaDestruction.USAGER, usager, "Marie Côté, responsable PRP",
                LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 24), null);
    }

    private static DemandeDInstruction finDeContrat(LocalDate fin) {
        return new DemandeDInstruction(PorteeDeLaDestruction.ETABLISSEMENT, null, "Jean Roy, DSI",
                LocalDate.of(2026, 11, 12), null, fin);
    }

    @Nested
    @DisplayName("Consignation")
    class Consignation {

        @Test
        @DisplayName("l'instruction ciblée est consignée avec son auteur pour l'organisme, son délai et l'exploitant")
        void ciblee() {
            VueInstructionDeDestruction vue = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER));

            assertThat(vue.portee()).isEqualTo(PorteeDeLaDestruction.USAGER);
            assertThat(vue.usager()).isEqualTo(USAGER);
            assertThat(vue.donneePar()).isEqualTo("Marie Côté, responsable PRP");
            assertThat(vue.consigneePar()).isEqualTo("exploitation");
            assertThat(vue.situation()).isEqualTo(SituationDeLInstruction.A_EXECUTER);
            assertThat(vue.joursRestants()).isEqualTo(7);
            assertThat(vue.finDuContrat()).isNull();
            assertThat(vue.execution()).isNull();
            assertThat(registre.instructions).hasSize(1);
        }

        @Test
        @DisplayName("un usager d'un autre établissement, ou inconnu, n'est pas visé; un usager manquant non plus")
        void usagerIntrouvable() {
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-AT", surUsager(USAGER)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(UUID.randomUUID())))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(registre.instructions).isEmpty();
        }

        @Test
        @DisplayName("au terme du contrat, la fin inscrite au registre des contrats fait courir les 60 jours")
        void finDeContratSelonLeRegistre() {
            contrats.enregistrer(new ContratDeLicence(ABITIBI, "Lot 1", LocalDate.of(2023, 11, 1), LocalDate.of(2026, 10, 31),
                    0, 0, null, 80, "Canada"));

            VueInstructionDeDestruction vue = detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 1, 1)));

            assertThat(vue.finDuContrat()).isEqualTo(LocalDate.of(2026, 10, 31));
            assertThat(vue.echeance()).isEqualTo(LocalDate.of(2026, 12, 30));
            assertThat(vue.usager()).isNull();
        }

        @Test
        @DisplayName("sans contrat inscrit, la fin saisie fait courir le délai; sans l'une ni l'autre, refus")
        void finDeContratSaisie() {
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(null)))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThat(detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))).echeance())
                    .isEqualTo(LocalDate.of(2026, 12, 31));
        }

        @Test
        @DisplayName("DYN-05 : « pas dans le futur » et les jours restants s'entendent du jour de l'établissement")
        void auJourDeLEtablissement() {
            // 2026-11-17 15:00 UTC : le 17 à Toronto, déjà le 18 (5 h) à Kiritimati.
            DemandeDInstruction recueLe18 = new DemandeDInstruction(PorteeDeLaDestruction.ETABLISSEMENT, null,
                    "Jean Roy, DSI", LocalDate.of(2026, 11, 18), null, LocalDate.of(2026, 11, 1));
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-AT", recueLe18))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("future");

            fuseauDeLAbitibi = ZoneId.of("Pacific/Kiritimati");
            VueInstructionDeDestruction vue = detruire.consigner(EXPLOITATION, "SQ-AT", recueLe18);

            assertThat(vue.echeance()).isEqualTo(LocalDate.of(2026, 12, 31));
            assertThat(vue.joursRestants()).as("du 18 au 31 décembre").isEqualTo(43);
            assertThat(detruire.lister(EXPLOITATION)).singleElement()
                    .extracting(VueInstructionDeDestruction::joursRestants).isEqualTo(43L);
        }

        @Test
        @DisplayName("une seule destruction de fin de contrat par établissement, et seulement s'il est clôturé")
        void uneSeuleSurCloture() {
            detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1)));

            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà consignée");
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-CN", finDeContrat(LocalDate.of(2026, 11, 1))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("clôturé");
        }

        @Test
        @DisplayName("réservé à l'exploitation; un établissement inconnu est introuvable")
        void reserve() {
            assertThatThrownBy(() -> detruire.consigner(administration(CAPITALE), "SQ-CN", surUsager(USAGER)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> detruire.consigner(EXPLOITATION, "SQ-XX", surUsager(USAGER)))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> detruire.lister(administration(CAPITALE))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> detruire.executer(administration(CAPITALE), "SQ-CN", UUID.randomUUID()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> detruire.attestation(administration(CAPITALE), "SQ-CN", UUID.randomUUID()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Exécution")
    class Execution {

        @Test
        @DisplayName("efface, inscrit le journal dans la même unité, une fois; la situation dit « dans le délai »")
        void unefois() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER)).identifiant();

            VueInstructionDeDestruction vue = detruire.executer(EXPLOITATION, "SQ-CN", instruction);

            assertThat(vue.situation()).isEqualTo(SituationDeLInstruction.EXECUTEE_DANS_LE_DELAI);
            assertThat(vue.execution().executeePar()).isEqualTo("exploitation");
            assertThat(vue.execution().lignesEffacees()).isEqualTo(3);
            assertThat(vue.execution().operations()).extracting(VueInstructionDeDestruction.VueOperation::table)
                    .containsExactly("usager", "mesure");
            assertThat(vue.execution().operations().get(0).empreinte()).isEqualTo("e".repeat(64));
            assertThat(vue.execution().conservations()).extracting(Conservation::table).containsExactly("journal_utilisation");
            assertThat(vue.execution().conserverJusquAu()).isEqualTo(LocalDate.of(2029, 11, 17));
            assertThat(vue.execution().methode()).isEqualTo(JournalDEffacement.METHODE);
            assertThat(effaceur.inscritDansLUnite).isTrue();
            assertThat(registre.journaux.get(instruction).sessions()).isEqualTo(SortDesSessions.REFUSEES);
            assertThat(comptes.questions).as("le compte de l'usager, relu dans l'unité de l'effacement")
                    .containsExactly("SQ-CN/" + USAGER + " (dans l'unité)");
            assertThatThrownBy(() -> detruire.executer(EXPLOITATION, "SQ-CN", instruction))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà été exécutée");
            assertThat(effaceur.effacements).isEqualTo(1);
            assertThat(effacementsCryptographiques).as("une destruction ciblée garde la clé de l'établissement")
                    .isEmpty();
            assertThat(contenusEffaces).as("les pièces jointes de l'usager, après l'effacement validé")
                    .containsExactly("SQ-CN/" + USAGER);
        }

        @Test
        @DisplayName("un recomptage non nul n'inscrit rien : la destruction est refusée en entier")
        void incomplet() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER)).identifiant();
            effaceur.restantes = 1;

            assertThatThrownBy(() -> detruire.executer(EXPLOITATION, "SQ-CN", instruction))
                    .isInstanceOf(EffacementIncomplet.class);
            assertThat(registre.journaux).isEmpty();
        }

        @Test
        @DisplayName("le compte de l'usager subsiste après l'effacement : ses sessions resteraient ouvertes, rien n'est inscrit")
        void compteDeLUsagerSubsistant() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER)).identifiant();
            comptes.enVigueur.add("SQ-CN/" + USAGER);

            assertThatThrownBy(() -> detruire.executer(EXPLOITATION, "SQ-CN", instruction))
                    .isInstanceOf(EffacementIncomplet.class).hasMessageContaining("sessions");
            assertThat(registre.journaux).isEmpty();
        }

        @Test
        @DisplayName("au terme du contrat, aucun compte de l'établissement ne doit rester; sinon rien n'est inscrit")
        void finDeContratSansCompteRestant() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))).identifiant();
            comptes.etablissementsPeuples.add(ABITIBI);

            assertThatThrownBy(() -> detruire.executer(EXPLOITATION, "SQ-AT", instruction))
                    .isInstanceOf(EffacementIncomplet.class);
            assertThat(registre.journaux).isEmpty();
            assertThat(effacementsCryptographiques).as("effacement refusé : la clé reste, l'établissement lisible")
                    .isEmpty();
            assertThat(contenusEffaces).as("effacement refusé : les contenus restent").isEmpty();

            comptes.etablissementsPeuples.clear();
            detruire.executer(EXPLOITATION, "SQ-AT", instruction);
            assertThat(effacementsCryptographiques).as("effacement validé : la clé de l'établissement est détruite")
                    .containsExactly("SQ-AT/exploitation");
            assertThat(contenusEffaces).containsExactly("SQ-AT/*");
            assertThat(registre.journaux.get(instruction).sessions()).isEqualTo(SortDesSessions.REFUSEES);
            assertThat(comptes.questions).containsExactly("SQ-AT/* (dans l'unité)", "SQ-AT/* (dans l'unité)");
        }

        @Test
        @DisplayName("l'instruction d'un autre établissement est introuvable par celui-ci")
        void cloisonnee() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER)).identifiant();

            assertThatThrownBy(() -> detruire.executer(EXPLOITATION, "SQ-AT", instruction))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("la fin de contrat ne s'exécute plus si l'établissement n'est plus clôturé")
        void finDeContratHorsCloture() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))).identifiant();
            etablissements.enregistrer(new Etablissement(ABITIBI, "Abitibi",
                    EtatDuTenant.EN_CLOTURE, Instant.parse("2026-01-01T00:00:00Z"),
                    "exploitation"));

            assertThatThrownBy(() -> detruire.executer(EXPLOITATION, "SQ-AT", instruction))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("clôturé");
            assertThat(effaceur.effacements).isZero();
        }
    }

    /** Une approbation d'épuration d'essai : elle vise ce qu'on lui dit, et rien d'autre. */
    private static ca.vinaitsolution.telesoin.domain.donnees.DestructionApprouvee approbation(boolean dossier,
                                                                                            boolean pieces) {
        return new ca.vinaitsolution.telesoin.domain.donnees.DestructionApprouvee() {
            @Override
            public IdentifiantEtablissement etablissement() {
                return CAPITALE;
            }

            @Override
            public String approuveePar() {
                return "admin.b";
            }

            @Override
            public Instant approuveeA() {
                return HORLOGE.instant();
            }

            @Override
            public String donneePar() {
                return "Épuration approuvée par admin.b";
            }

            @Override
            public boolean vise(UUID usager) {
                return dossier && USAGER.equals(usager);
            }

            @Override
            public boolean viseDesPieces(UUID usager) {
                return pieces && USAGER.equals(usager);
            }
        };
    }

    @Nested
    @DisplayName("Pièces jointes sur approbation (ADR-0091)")
    class PiecesSurApprobation {

        private final UUID piece = UUID.fromString("22222222-2222-4222-8222-222222222222");

        @Test
        @DisplayName("consigne une instruction PIECES_JOINTES qui nomme chaque pièce, l'exécute, et n'efface que leurs contenus")
        void efface() {
            VueInstructionDeDestruction vue = detruire.detruireDesPiecesSurApprobation(approbation(false, true), USAGER,
                    Set.of(piece));

            assertThat(vue.portee()).isEqualTo(PorteeDeLaDestruction.PIECES_JOINTES);
            assertThat(vue.usager()).isEqualTo(USAGER);
            assertThat(vue.pieces()).containsExactly(piece);
            assertThat(vue.execution().executeePar()).isEqualTo("admin.b");
            assertThat(registre.journaux.get(vue.identifiant()).sessions()).isEqualTo(SortDesSessions.REFUSEES);
            assertThat(comptes.questions).as("aucun compte n'est visé : celui de l'usager demeure").isEmpty();
            assertThat(contenusEffaces).containsExactly("SQ-CN/" + USAGER + "/1 pièce(s)");
            assertThat(effacementsCryptographiques).isEmpty();
        }

        @Test
        @DisplayName("une approbation qui ne vise que le dossier n'ouvre pas les pièces, ni l'inverse")
        void cloisonne() {
            assertThatThrownBy(() -> detruire.detruireDesPiecesSurApprobation(approbation(true, false), USAGER,
                    Set.of(piece))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pièces jointes");
            assertThatThrownBy(() -> detruire.detruireSurApprobation(approbation(false, true), USAGER))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne vise pas la destruction");
            assertThat(effaceur.effacements).isZero();
        }

        @Test
        @DisplayName("un usager absent de l'établissement : rien n'est consigné")
        void usagerAbsent() {
            effaceur.usagers.put(CAPITALE, Set.of());
            assertThatThrownBy(() -> detruire.detruireDesPiecesSurApprobation(approbation(false, true), USAGER,
                    Set.of(piece))).isInstanceOf(RessourceIntrouvable.class);
            assertThat(registre.instructions).isEmpty();
        }
    }

    @Nested
    @DisplayName("Attestation et consultation")
    class Attestation {

        @Test
        @DisplayName("l'exploitation liste tout, et produit l'attestation d'une instruction exécutée seulement")
        void exploitation() {
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))).identifiant();
            detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER));

            assertThatThrownBy(() -> detruire.attestation(EXPLOITATION, "SQ-AT", instruction))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas encore exécutée");
            detruire.executer(EXPLOITATION, "SQ-AT", instruction);

            AttestationDeDestruction attestation = detruire.attestation(EXPLOITATION, "SQ-AT", instruction);
            assertThat(attestation.titre()).contains("annexe 10.23.06 C");
            assertThat(attestation.rubriques().get(0).lignes()).contains("Établissement : Abitibi (SQ-AT)");
            assertThat(detruire.lister(EXPLOITATION)).hasSize(2);
        }

        @Test
        @DisplayName("DYN-05 : l'attestation date l'exécution au fuseau de l'établissement, même après l'effacement de ses paramètres")
        void attestationAuFuseauDeLEtablissement() {
            // Un fuseau aux règles stables : celles de Vancouver changent (heure avancée permanente en Colombie-Britannique),
            // et l'heure attendue dépendait de la version de la base des fuseaux de la JVM.
            fuseauDeLAbitibi = ZoneId.of("America/Halifax");
            UUID instruction = detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))).identifiant();
            detruire.executer(EXPLOITATION, "SQ-AT", instruction);
            // La destruction de fin de contrat efface le fuseau fixé : l'établissement retombe sur celui de la plateforme.
            fuseauDeLAbitibi = HORLOGE.getZone();

            List<String> execution = detruire.attestation(EXPLOITATION, "SQ-AT", instruction).rubriques().get(1).lignes();

            // 15:00 UTC, 11 h à Halifax (heure normale de l'Atlantique); l'abréviation du fuseau suit la langue de la JVM.
            assertThat(String.join("\n", execution)).contains("Début : 2026-11-17 11:00:00", "Fin : 2026-11-17 11:00:00");
            assertThat(registre.journaux.get(instruction).fuseau()).isEqualTo(ZoneId.of("America/Halifax"));
        }

        @Test
        @DisplayName("l'établissement ne voit que ses instructions, et télécharge le compte rendu de la sienne")
        void etablissement() {
            UUID chezNous = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER)).identifiant();
            UUID ailleurs = detruire.consigner(EXPLOITATION, "SQ-AT", finDeContrat(LocalDate.of(2026, 11, 1))).identifiant();
            detruire.executer(EXPLOITATION, "SQ-CN", chezNous);

            assertThat(consulter.lister(administration(CAPITALE))).extracting(VueInstructionDeDestruction::identifiant)
                    .containsExactly(chezNous);
            assertThat(consulter.attestation(administration(CAPITALE), chezNous).titre()).startsWith("Compte rendu");
            assertThatThrownBy(() -> consulter.attestation(administration(CAPITALE), ailleurs))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("hors de l'administration, rien; un établissement absent du registre ne rend pas d'attestation")
        void reserveeALAdministration() {
            ContexteAutorisation intervenant = new ContexteAutorisation("inf", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
            assertThatThrownBy(() -> consulter.lister(intervenant)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.attestation(intervenant, UUID.randomUUID())).isInstanceOf(AccesRefuse.class);

            UUID chezNous = detruire.consigner(EXPLOITATION, "SQ-CN", surUsager(USAGER)).identifiant();
            etablissements.parCode.remove(CAPITALE);
            assertThatThrownBy(() -> consulter.attestation(administration(CAPITALE), chezNous))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    private static final class EtablissementsEnMemoire implements DepotEtablissements {
        private final Map<IdentifiantEtablissement, Etablissement> parCode = new LinkedHashMap<>();

        @Override
        public List<Etablissement> tous() {
            return List.copyOf(parCode.values());
        }

        @Override
        public Optional<Etablissement> parIdentifiant(IdentifiantEtablissement identifiant) {
            return Optional.ofNullable(parCode.get(identifiant));
        }

        @Override
        public void enregistrer(Etablissement etablissement) {
            parCode.put(etablissement.identifiant(), etablissement);
        }
    }

    private static final class ContratsEnMemoire implements DepotContrats {
        private final Map<IdentifiantEtablissement, ContratDeLicence> parEtablissement = new HashMap<>();

        @Override
        public Optional<ContratDeLicence> de(IdentifiantEtablissement etablissement) {
            return Optional.ofNullable(parEtablissement.get(etablissement));
        }

        @Override
        public void enregistrer(ContratDeLicence contrat) {
            parEtablissement.put(contrat.etablissement(), contrat);
        }
    }

    private static final class RegistreEnMemoire implements DepotDestructions {
        private final List<InstructionDeDestruction> instructions = new ArrayList<>();
        private final Map<UUID, JournalDEffacement> journaux = new HashMap<>();
        private boolean dansLUnite;

        @Override
        public void consigner(InstructionDeDestruction instruction) {
            instructions.add(0, instruction);
        }

        @Override
        public void inscrire(JournalDEffacement journal) {
            assertThat(dansLUnite).as("le journal s'inscrit dans l'unité de l'effacement").isTrue();
            journaux.put(journal.instruction().consignation().identifiant(), journal);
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
            return Optional.ofNullable(journaux.get(instruction.consignation().identifiant()));
        }
    }

    /** Efface « pour de faux », mais dans une unité : le journal ne s'inscrit qu'à l'intérieur. */
    private static final class EffaceurDEssai implements EffaceurDeDonnees {
        private final RegistreEnMemoire registre;
        private final Map<IdentifiantEtablissement, Set<UUID>> usagers = new HashMap<>();
        private long restantes;
        private int effacements;
        private boolean inscritDansLUnite;

        EffaceurDEssai(RegistreEnMemoire registre) {
            this.registre = registre;
        }

        @Override
        public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
            return usagers.getOrDefault(etablissement, Set.of()).contains(usager);
        }

        @Override
        public JournalDEffacement effacer(InstructionDeDestruction instruction,
                                          Function<Effacement, JournalDEffacement> consigner) {
            effacements++;
            registre.dansLUnite = true;
            try {
                JournalDEffacement journal = consigner.apply(new Effacement(List.of(
                        new OperationDEffacement("usager", 1, new Empreinte("e".repeat(64)), restantes),
                        new OperationDEffacement("mesure", 2, new Empreinte("f".repeat(64)), 0)),
                        List.of(new Conservation("journal_utilisation", "chaîne")), HORLOGE.instant(), HORLOGE.instant()));
                inscritDansLUnite = registre.journaux.containsKey(instruction.consignation().identifiant());
                return journal;
            } finally {
                registre.dansLUnite = false;
            }
        }
    }

    /** Comptes subsistants, interrogés en notant s'ils le sont dans l'unité de l'effacement. */
    private static final class ComptesDEssai implements ComptesSubsistants {
        private final RegistreEnMemoire registre;
        private final Set<String> enVigueur = new java.util.HashSet<>();
        private final Set<IdentifiantEtablissement> etablissementsPeuples = new java.util.HashSet<>();
        private final List<String> questions = new ArrayList<>();

        ComptesDEssai(RegistreEnMemoire registre) {
            this.registre = registre;
        }

        @Override
        public boolean subsiste(String identite, IdentifiantEtablissement etablissement) {
            String cle = etablissement.code() + "/" + identite;
            questions.add(cle + unite());
            return enVigueur.contains(cle);
        }

        @Override
        public boolean auMoinsUnDans(IdentifiantEtablissement etablissement) {
            questions.add(etablissement.code() + "/*" + unite());
            return etablissementsPeuples.contains(etablissement);
        }

        private String unite() {
            return registre.dansLUnite ? " (dans l'unité)" : " (hors de l'unité)";
        }
    }
}
