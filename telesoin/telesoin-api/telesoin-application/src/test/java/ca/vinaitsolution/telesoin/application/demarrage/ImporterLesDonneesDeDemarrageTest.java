package ca.vinaitsolution.telesoin.application.demarrage;

import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.EcritureAtomique;
import ca.vinaitsolution.telesoin.domain.demarrage.FichierDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDeLigne;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDuSuivi;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 19.13 (ADR-0128) — l'import des dossiers de démarrage : simulation sans écriture, exécution idempotente en
 * une transaction, rapport conservé, permission propre en refus par défaut.
 */
@DisplayName("Importer les données de démarrage (critère 19.13, ADR-0128)")
class ImporterLesDonneesDeDemarrageTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-11-26T15:00:00Z");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe INACTIVE = new IdentifiantEquipe(UUID.randomUUID());
    private static final ContexteAutorisation ADMIN = new ContexteAutorisation("admin.demarrage", ICI, Set.of(),
            Set.of(Role.ROLE_TS_ADMINISTRATION));

    private DepotsEnMemoire.Usagers usagers;
    private DepotsEnMemoire.Episodes suivis;
    private Rapports rapports;
    private int transactions;
    private ImporterLesDonneesDeDemarrage cas;

    /** Les rapports conservés, en mémoire. */
    static final class Rapports implements DepotRapportsDeDemarrage {
        final List<RapportDeDemarrage> contenu = new ArrayList<>();

        @Override
        public void enregistrer(RapportDeDemarrage rapport) {
            contenu.add(rapport);
        }

        @Override
        public List<Resume> recents(ContexteAutorisation contexte, int limite) {
            return contenu.reversed().stream().filter(rapport -> rapport.etablissement().equals(contexte.etablissement()))
                    .limit(limite).map(rapport -> new Resume(rapport.identifiant(), rapport.auteur(), rapport.le(),
                            rapport.nomFichier(), rapport.empreinte(), rapport.comptes())).toList();
        }

        @Override
        public Optional<RapportDeDemarrage> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
            return contenu.stream().filter(rapport -> rapport.identifiant().equals(identifiant))
                    .filter(rapport -> rapport.etablissement().equals(contexte.etablissement())).findFirst();
        }
    }

    @BeforeEach
    void preparer() {
        usagers = new DepotsEnMemoire.Usagers();
        suivis = new DepotsEnMemoire.Episodes();
        rapports = new Rapports();
        DepotsEnMemoire.RedactionProtocoles protocoles = new DepotsEnMemoire.RedactionProtocoles();
        protocoles.publier(new VersionPubliee("INSUF-CARD", 2, ICI, "Insuffisance cardiaque",
                List.of(new ParametreSuivi(Parametre.POIDS, Duration.ofHours(24), Duration.ofHours(2), null)),
                List.of(), List.of(), MAINTENANT, "pilotage"));
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPE, ICI, "CLSC-NORD", "Soutien à domicile",
                Set.of("inf.tremblay")));
        Equipe inactive = Equipe.constituer(INACTIVE, ICI, "CLSC-NORD", "Ancienne équipe", Set.of("inf.roy"));
        inactive.desactiver();
        organisation.enregistrerEquipe(inactive);
        EcritureAtomique transaction = new EcritureAtomique() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                transactions++;
                return travail.get();
            }
        };
        cas = new ImporterLesDonneesDeDemarrage(
                new ImporterLesDonneesDeDemarrage.Registres(usagers, suivis, DossiersEnLectureSeule.AUCUN),
                new ImporterLesDonneesDeDemarrage.Referentiels(protocoles, organisation, contexte -> true),
                new ImporterLesDonneesDeDemarrage.Ecriture(rapports, transaction, UUID::randomUUID),
                etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("America/Toronto")));
    }

    private static Map<String, String> ligne(String nam, String nom, String protocole, String version, String equipe) {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("nam", nam);
        champs.put("nom", nom);
        champs.put("prenom", "Louise");
        champs.put("date_de_naissance", "1948-03-12");
        champs.put("protocole", protocole);
        champs.put("version_protocole", version);
        champs.put("equipe", equipe);
        return champs;
    }

    @SafeVarargs
    private static FichierDeDemarrage fichier(Map<String, String>... lignes) {
        List<FichierDeDemarrage.Ligne> lues = new ArrayList<>();
        for (int rang = 0; rang < lignes.length; rang++) {
            lues.add(new FichierDeDemarrage.Ligne(rang + 2, lignes[rang]));
        }
        return new FichierDeDemarrage("cohorte.csv", "ab12", lues);
    }

    private static FichierDeDemarrage cohorte() {
        return fichier(ligne("TREL48031212", "Tremblay", "INSUF-CARD", "2", EQUIPE.toString()),
                ligne("GAGR52110518", "Gagnon", "", "", ""),
                ligne("LAVJ50010111", "Lavoie", "INSUF-CARD", "2", INACTIVE.toString()));
    }

    @Test
    @DisplayName("la simulation contrôle et rapproche, sans rien écrire ni conserver")
    void simulation() {
        RapportDeDemarrage rapport = cas.simuler(ADMIN, cohorte());

        assertThat(rapport.simulation()).isTrue();
        assertThat(rapport.lignes()).extracting(RapportDeDemarrage.Ligne::issue)
                .containsExactly(IssueDeLigne.NOUVEL_USAGER, IssueDeLigne.NOUVEL_USAGER, IssueDeLigne.REFUSEE);
        assertThat(rapport.lignes().get(2).raison()).contains("n'est plus active");
        assertThat(rapport.comptes()).isEqualTo(new RapportDeDemarrage.Comptes(3, 2, 0, 0, 1, 1, 0));
        assertThat(rapport.auteur()).isEqualTo("admin.demarrage");
        assertThat(rapport.le()).isEqualTo(MAINTENANT);
        assertThat(rapport.nomFichier()).isEqualTo("cohorte.csv");
        assertThat(usagers.contenu).isEmpty();
        assertThat(suivis.contenu).isEmpty();
        assertThat(rapports.contenu).isEmpty();
        assertThat(transactions).isZero();
    }

    @Test
    @DisplayName("l'exécution crée les fiches, ouvre les suivis et conserve son rapport, en une transaction")
    void execution() {
        RapportDeDemarrage rapport = cas.executer(ADMIN, cohorte());

        assertThat(rapport.simulation()).isFalse();
        assertThat(transactions).isOne();
        assertThat(usagers.contenu).extracting(usager -> usager.nam().valeur())
                .containsExactly("TREL48031212", "GAGR52110518");
        assertThat(usagers.contenu).allSatisfy(usager -> {
            assertThat(usager.source()).isEqualTo(SourceUsager.FICHIER);
            assertThat(usager.etablissement()).isEqualTo(ICI);
        });
        assertThat(suivis.contenu).singleElement().satisfies(episode -> {
            assertThat(episode.usager()).isEqualTo(usagers.contenu.getFirst().identifiant());
            assertThat(episode.protocole()).contains(new ProtocoleDuSuivi("INSUF-CARD", 2));
            assertThat(episode.equipeResponsable()).contains(EQUIPE);
            assertThat(episode.activeA()).isEqualTo(MAINTENANT);
        });
        assertThat(rapport.lignes().getFirst().usager()).isEqualTo(usagers.contenu.getFirst().identifiant());
        assertThat(rapport.lignes().get(2).usager()).isNull();
        assertThat(rapports.contenu).containsExactly(rapport);
    }

    @Test
    @DisplayName("rejouer le même fichier ne crée rien de plus : tout est retrouvé, aucun suivi rouvert")
    void idempotence() {
        cas.executer(ADMIN, cohorte());

        RapportDeDemarrage rejoue = cas.executer(ADMIN, cohorte());

        assertThat(usagers.contenu).hasSize(2);
        assertThat(suivis.contenu).hasSize(1);
        assertThat(rejoue.comptes()).isEqualTo(new RapportDeDemarrage.Comptes(3, 0, 2, 0, 1, 0, 1));
        assertThat(rejoue.lignes().getFirst().suivi()).isEqualTo(IssueDuSuivi.DEJA_OUVERT);
        assertThat(rapports.contenu).hasSize(2);
    }

    @Test
    @DisplayName("une fiche divergente n'est pas touchée : la ligne est à trancher, la fiche désignée")
    void divergente() {
        Usager existante = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay-Côté", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "inscription");
        usagers.enregistrer(existante);

        RapportDeDemarrage rapport = cas.executer(ADMIN, fichier(ligne("TREL48031212", "Tremblay", "INSUF-CARD", "2",
                EQUIPE.toString())));

        assertThat(rapport.lignes()).singleElement().satisfies(ligne -> {
            assertThat(ligne.issue()).isEqualTo(IssueDeLigne.A_TRANCHER);
            assertThat(ligne.usager()).isEqualTo(existante.identifiant());
            assertThat(ligne.ecarts()).containsExactly("nom");
        });
        assertThat(usagers.contenu).singleElement().satisfies(usager -> assertThat(usager.nom())
                .isEqualTo("Tremblay-Côté"));
        assertThat(suivis.contenu).isEmpty();
    }

    @Test
    @DisplayName("le rapprochement se fait sous l'établissement de la personne qui importe")
    void cloisonnement() {
        usagers.enregistrer(Usager.inscrire(VOISIN, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Autre", "Nom", LocalDate.of(1950, 1, 1), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "x"));

        RapportDeDemarrage rapport = cas.simuler(ADMIN, fichier(ligne("TREL48031212", "Tremblay", "", "", "")));

        assertThat(rapport.lignes().getFirst().issue()).isEqualTo(IssueDeLigne.NOUVEL_USAGER);
    }

    @Test
    @DisplayName("un dossier archivé ne reçoit aucun suivi")
    void archive() {
        Usager louise = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "inscription");
        usagers.enregistrer(louise);
        ImporterLesDonneesDeDemarrage avecArchive = new ImporterLesDonneesDeDemarrage(
                new ImporterLesDonneesDeDemarrage.Registres(usagers, suivis, new DossiersEnLectureSeule() {
                    @Override
                    public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
                        return etablissement.equals(ICI) && usager.equals(louise.identifiant());
                    }

                    @Override
                    public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
                        return Set.of(louise.identifiant());
                    }
                }), new ImporterLesDonneesDeDemarrage.Referentiels(new DepotsEnMemoire.RedactionProtocoles() {
                    @Override
                    public Optional<VersionPubliee> version(ContexteAutorisation contexte, String code, int version) {
                        return Optional.of(new VersionPubliee(code, version, ICI, "P", List.of(new ParametreSuivi(
                                Parametre.POIDS, Duration.ofHours(24), Duration.ofHours(2), null)), List.of(),
                                List.of(), MAINTENANT, "pilotage"));
                    }
                }, organisationAvecLEquipe(), contexte -> true),
                new ImporterLesDonneesDeDemarrage.Ecriture(rapports, transactionDirecte(), UUID::randomUUID),
                etablissement -> Clock.fixed(MAINTENANT, ZoneId.of("UTC")));

        RapportDeDemarrage rapport = avecArchive.executer(ADMIN, fichier(ligne("TREL48031212", "Tremblay", "INSUF-CARD",
                "2", EQUIPE.toString())));

        assertThat(rapport.lignes().getFirst().raison()).contains("archivé");
        assertThat(suivis.contenu).isEmpty();
    }

    @Test
    @DisplayName("les rapports exécutés se relisent, les plus récents d'abord; un identifiant inconnu est introuvable")
    void rapports() {
        RapportDeDemarrage premier = cas.executer(ADMIN, cohorte());
        RapportDeDemarrage second = cas.executer(ADMIN, cohorte());

        assertThat(cas.rapports(ADMIN)).extracting(DepotRapportsDeDemarrage.Resume::identifiant)
                .containsExactly(second.identifiant(), premier.identifiant());
        assertThat(cas.rapport(ADMIN, premier.identifiant())).isEqualTo(premier);
        UUID inconnu = UUID.randomUUID();
        assertThatThrownBy(() -> cas.rapport(ADMIN, inconnu)).isInstanceOf(RessourceIntrouvable.class)
                .hasMessage("Aucun rapport d'import de démarrage ne porte cet identifiant.");
        ContexteAutorisation voisin = new ContexteAutorisation("admin.voisin", VOISIN, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
        assertThat(cas.rapports(voisin)).isEmpty();
        assertThatThrownBy(() -> cas.rapport(voisin, premier.identifiant())).isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("le format documente les colonnes, les requises et le gabarit")
    void format() {
        ImporterLesDonneesDeDemarrage.VueFormat format = cas.format(ADMIN);

        assertThat(format.colonnes()).hasSize(9).first()
                .isEqualTo(new ImporterLesDonneesDeDemarrage.VueColonne("nam", true));
        assertThat(format.colonnes()).filteredOn(ImporterLesDonneesDeDemarrage.VueColonne::requise).hasSize(4);
        assertThat(format.entete()).hasSize(9).startsWith("nam");
        assertThat(format.exemple()).hasSize(9).startsWith("TREL48031212");
    }

    @Test
    @DisplayName("refus par défaut : sans la permission, ni format, ni simulation, ni exécution, ni rapport")
    void permission() {
        ContexteAutorisation inscription = new ContexteAutorisation("agent", ICI, Set.of(),
                Set.of(Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE));
        ContexteAutorisation roleSansPermission = ADMIN.avecPermissions(Set.of("referentiel.referentiels.administrer"));
        ContexteAutorisation rolePersonnalise = new ContexteAutorisation("migration", ICI, Set.of(), Set.of())
                .avecPermissions(Set.of(ImporterLesDonneesDeDemarrage.IMPORTER));

        for (ContexteAutorisation refuse : List.of(inscription, roleSansPermission)) {
            assertThatThrownBy(() -> cas.format(refuse)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cas.simuler(refuse, cohorte())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cas.executer(refuse, cohorte())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cas.rapports(refuse)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cas.rapport(refuse, UUID.randomUUID())).isInstanceOf(AccesRefuse.class);
        }
        assertThat(usagers.contenu).isEmpty();
        assertThat(cas.simuler(rolePersonnalise, cohorte()).lignes()).hasSize(3);
    }

    private static DepotsEnMemoire.Organisation organisationAvecLEquipe() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPE, ICI, "CLSC-NORD", "Soutien à domicile",
                Set.of("inf.tremblay")));
        return organisation;
    }

    private static EcritureAtomique transactionDirecte() {
        return new EcritureAtomique() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return travail.get();
            }
        };
    }
}
