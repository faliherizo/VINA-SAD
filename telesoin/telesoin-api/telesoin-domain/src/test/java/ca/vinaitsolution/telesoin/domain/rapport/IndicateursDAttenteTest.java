package ca.vinaitsolution.telesoin.domain.rapport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.DemandeEnAttente.Regroupement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Indicateurs d'attente d'un premier service et cibles de l'établissement (addenda 1, Q33; ADR-0175). */
class IndicateursDAttenteTest {

    private static final IdentifiantEtablissement ETABLISSEMENT = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant DATE = Instant.parse("2026-11-30T12:00:00Z");
    private static final LocalDate JOUR = LocalDate.parse("2026-11-30");
    private static final Instant DEBUT = DATE.minus(Duration.ofDays(30));
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(560, 1));
    private static final IdentifiantEquipe AUTRE_EQUIPE = new IdentifiantEquipe(new UUID(560, 2));
    private static final Regroupement SAPA = new Regroupement(valeur(11), "SAPA");
    private static final Regroupement SOINS = new Regroupement(valeur(21), "Soins infirmiers");
    private static final Regroupement AIDE = new Regroupement(valeur(22), "Aide à domicile");
    private static final Regroupement URGENTE = new Regroupement(valeur(31), "Urgente");
    private static final Regroupement USUELLE = new Regroupement(valeur(32), "Usuelle");

    private static IdentifiantValeur valeur(long rang) {
        return new IdentifiantValeur(new UUID(5600, rang));
    }

    private static IdentifiantUsager usager(long rang) {
        return new IdentifiantUsager(new UUID(5601, rang));
    }

    private static DemandeEnAttente demande(long rang, long usager, Regroupement service, Instant recue,
                                            Instant servie, Instant close) {
        return new DemandeEnAttente(new UUID(5602, rang), usager(usager), EQUIPE, SAPA, service, USUELLE, recue,
                servie, close, false);
    }

    private static Instant jour(String jour) {
        return Instant.parse(jour + "T12:00:00Z");
    }

    private static CibleDIndicateur cible(IndicateurCible indicateur, StatistiqueCiblee statistique,
                                          PorteeDeCible portee, String valeur, String du, String au, Instant le) {
        return new CibleDIndicateur(UUID.nameUUIDFromBytes(le.toString().getBytes()), ETABLISSEMENT, indicateur,
                statistique, portee, valeur == null ? null : new BigDecimal(valeur),
                new CibleDIndicateur.Validite(LocalDate.parse(du), au == null ? null : LocalDate.parse(au)),
                "Entente de gestion", new CibleDIndicateur.Declaration("pilote", le));
    }

    private static IndicateursDAttente indicateurs(CibleDIndicateur... cibles) {
        return new IndicateursDAttente(CiblesDeLEtablissement.de(List.of(cibles)), JOUR);
    }

    private static List<String> ligne(List<List<String>> lignes, String niveau, String regroupement) {
        return lignes.stream().filter(l -> l.get(0).equals(niveau) && l.get(1).equals(regroupement)).findFirst()
                .orElseThrow();
    }

    @Nested
    @DisplayName("Usagers en attente d'un premier service")
    class UsagersEnAttente {

        @Test
        @DisplayName("CE-01 : un usager compte une fois, quel que soit le nombre de ses demandes")
        void usagerUneFois() {
            List<DemandeEnAttente> faits = List.of(demande(1, 1, SOINS, jour("2026-11-01"), null, null),
                    demande(2, 1, AIDE, jour("2026-11-02"), null, null),
                    new DemandeEnAttente(new UUID(5602, 3), usager(2), EQUIPE, null, SOINS, URGENTE,
                            jour("2026-11-03"), null, null, true));

            List<List<String>> lignes = indicateurs().usagersEnAttente(faits, DATE);

            assertThat(lignes.get(0)).containsExactly("ETABLISSEMENT", "", "2", "3", "1", "", "", "", "A_FIXER");
            assertThat(ligne(lignes, "PROGRAMME", "SAPA")).startsWith("PROGRAMME", "SAPA", "1", "2", "0");
            assertThat(ligne(lignes, "SERVICE", "Soins infirmiers")).startsWith("SERVICE", "Soins infirmiers", "2",
                    "2", "1");
            assertThat(ligne(lignes, "PRIORITE", "Urgente")).startsWith("PRIORITE", "Urgente", "1", "1", "1");
            assertThat(lignes).extracting(l -> l.get(0)).containsExactly("ETABLISSEMENT", "PROGRAMME", "SERVICE",
                    "SERVICE", "PRIORITE", "PRIORITE");
        }

        @Test
        @DisplayName("CE-02 : le premier service met fin à l'attente")
        void premierService() {
            List<DemandeEnAttente> faits = List.of(demande(1, 1, SOINS, jour("2026-11-01"), jour("2026-11-20"), null));

            assertThat(indicateurs().usagersEnAttente(faits, jour("2026-11-15")).get(0).get(2)).isEqualTo("1");
            assertThat(indicateurs().usagersEnAttente(faits, DATE)).hasSize(1).first()
                    .satisfies(l -> assertThat(l.get(2)).isEqualTo("0"));
        }

        @Test
        @DisplayName("CE-03 : une demande close sans service sort de l'attente à sa clôture")
        void closeSansService() {
            List<DemandeEnAttente> faits = List.of(demande(1, 1, SOINS, jour("2026-11-01"), null, jour("2026-11-10")));

            assertThat(indicateurs().usagersEnAttente(faits, jour("2026-11-05")).get(0).get(2)).isEqualTo("1");
            assertThat(indicateurs().usagersEnAttente(faits, jour("2026-11-15")).get(0).get(2)).isEqualTo("0");
        }

        @Test
        @DisplayName("sans aucune demande, aucun regroupement : le rapport dit l'absence de données, pas des zéros")
        void aucuneDemande() {
            assertThat(indicateurs().usagersEnAttente(List.of(), DATE)).isEmpty();
            assertThat(indicateurs().dureesDeLAttente(List.of(), DEBUT, DATE)).isEmpty();
        }

        @Test
        @DisplayName("une demande reçue après la date n'attend pas encore")
        void recueApres() {
            assertThat(demande(1, 1, SOINS, DATE, null, null).enAttenteA(DATE)).isFalse();
            assertThat(demande(1, 1, SOINS, DATE.minusSeconds(1), DATE, DATE).enAttenteA(DATE)).isTrue();
        }

        @Test
        @DisplayName("CE-05 et CE-06 : sans cible, à fixer; au-dessus de la cible, non atteinte et écart signé")
        void comparaisonALaCible() {
            List<DemandeEnAttente> faits = List.of(demande(1, 1, SOINS, jour("2026-11-01"), null, null),
                    demande(2, 2, SOINS, jour("2026-11-01"), null, null));
            CibleDIndicateur uneCible = cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "1", "2026-01-01", null, jour("2026-01-01"));
            CibleDIndicateur duService = cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    new PorteeDeCible(NiveauDeRegroupement.SERVICE, SOINS.valeur()), "2.5", "2026-01-01", null,
                    jour("2026-01-02"));

            List<List<String>> lignes = indicateurs(uneCible, duService).usagersEnAttente(faits, DATE);

            assertThat(lignes.get(0)).containsExactly("ETABLISSEMENT", "", "2", "2", "0", "NOMBRE", "1", "+1",
                    "NON_ATTEINTE");
            assertThat(ligne(lignes, "SERVICE", "Soins infirmiers")).endsWith("NOMBRE", "2.5", "-0.5", "ATTEINTE");
            assertThat(ligne(lignes, "PRIORITE", "Usuelle")).endsWith("", "", "", "A_FIXER");
        }
    }

    @Nested
    @DisplayName("Durée de l'attente")
    class Duree {

        private final List<DemandeEnAttente> servies = List.of(
                demande(1, 1, SOINS, jour("2026-11-01"), jour("2026-11-11"), null),
                demande(2, 2, SOINS, jour("2026-11-01"), jour("2026-11-21"), null),
                demande(3, 3, AIDE, jour("2026-09-30"), jour("2026-11-29"), null));

        @Test
        @DisplayName("CE-04 : moyenne, médiane et tranches de l'attente écoulée jusqu'au premier service")
        void ecoulee() {
            List<List<String>> lignes = indicateurs().dureesDeLAttente(servies, DEBUT, DATE);

            assertThat(lignes.get(0)).containsExactly("ETABLISSEMENT", "", "EN_COURS", "0", "0", "0", "0", "0", "0",
                    "0", "0", "0", "", "", "", "A_FIXER");
            assertThat(lignes.get(1)).containsExactly("ETABLISSEMENT", "", "ECOULEE", "3", "30.0", "20.0", "52.0",
                    "2", "1", "0", "0", "0", "", "", "", "A_FIXER");
            assertThat(lignes).extracting(l -> l.get(0) + "/" + l.get(1) + "/" + l.get(2)).containsExactly(
                    "ETABLISSEMENT//EN_COURS", "ETABLISSEMENT//ECOULEE", "PROGRAMME/SAPA/ECOULEE",
                    "SERVICE/Aide à domicile/ECOULEE", "SERVICE/Soins infirmiers/ECOULEE", "PRIORITE/Usuelle/ECOULEE");
        }

        @Test
        @DisplayName("l'attente en cours se mesure à la fin de la période; une demande servie avant le début n'y est pas")
        void enCours() {
            List<DemandeEnAttente> faits = List.of(demande(1, 1, SOINS, jour("2026-10-31"), null, null),
                    demande(2, 2, SOINS, jour("2026-05-01"), jour("2026-06-01"), null));

            List<List<String>> lignes = indicateurs().dureesDeLAttente(faits, DEBUT, DATE);

            assertThat(lignes.get(0)).startsWith("ETABLISSEMENT", "", "EN_COURS", "1", "30.0", "30.0", "30.0", "1");
            assertThat(lignes.get(1)).startsWith("ETABLISSEMENT", "", "ECOULEE", "0");
        }

        @Test
        @DisplayName("CE-07 : une cible de durée porte sa statistique; une série vide est sans mesure")
        void cibleDeDuree() {
            CibleDIndicateur mediane = cible(IndicateurCible.DUREE_DE_L_ATTENTE, StatistiqueCiblee.MEDIANE,
                    PorteeDeCible.ETABLISSEMENT, "30", "2026-01-01", null, jour("2026-01-01"));

            List<List<String>> lignes = indicateurs(mediane).dureesDeLAttente(servies, DEBUT, DATE);

            assertThat(lignes.get(0)).endsWith("MEDIANE", "30.0", "", "SANS_MESURE");
            assertThat(lignes.get(1)).endsWith("MEDIANE", "30.0", "-10.0", "ATTEINTE");
        }

        @Test
        @DisplayName("chaque statistique se lit pour sa cible")
        void statistiques() {
            StatistiquesDAttente stats = StatistiquesDAttente.de(List.of(Duration.ofDays(10), Duration.ofDays(400),
                    Duration.ofDays(100), Duration.ofDays(200)));

            assertThat(stats.valeur(StatistiqueCiblee.NOMBRE)).isEqualByComparingTo("4");
            assertThat(stats.valeur(StatistiqueCiblee.MOYENNE)).isEqualByComparingTo("177.5");
            assertThat(stats.valeur(StatistiqueCiblee.MEDIANE)).isEqualByComparingTo("150.0");
            assertThat(stats.valeur(StatistiqueCiblee.PERCENTILE_90)).isEqualByComparingTo("340.0");
            assertThat(stats.parTranche()).containsExactly(1, 0, 1, 1, 1);
            assertThat(TrancheDAttente.de(Duration.ofDays(30).plusHours(23))).isEqualTo(TrancheDAttente.JUSQU_A_30_JOURS);
            assertThat(TrancheDAttente.DE_31_A_90_JOURS.colonne()).isEqualTo("de_31_a_90_jours");
        }
    }

    @Nested
    @DisplayName("Détail d'une ligne (critère 11.2)")
    class Detail {

        @Test
        @DisplayName("les demandes en attente de la ligne, la plus ancienne d'abord, bornées à la portée d'équipe")
        void detail() {
            List<DemandeEnAttente> faits = List.of(demande(2, 2, SOINS, jour("2026-11-10"), null, null),
                    demande(1, 1, SOINS, jour("2026-11-01"), null, null),
                    demande(3, 3, AIDE, jour("2026-11-01"), null, null),
                    demande(4, 4, SOINS, jour("2026-11-01"), jour("2026-11-02"), null),
                    new DemandeEnAttente(new UUID(5602, 5), usager(5), AUTRE_EQUIPE, SAPA, SOINS, USUELLE,
                            jour("2026-11-01"), null, null, true));

            List<LigneDeDetail> lues = IndicateursDAttente.detail(faits, DATE,
                    Map.of("niveau", "SERVICE", "regroupement", "Soins infirmiers"), PorteeDeLecture.equipes(
                            Set.of(EQUIPE)));

            assertThat(lues).extracting(LigneDeDetail::reference).containsExactly(new UUID(5602, 1).toString(),
                    new UUID(5602, 2).toString());
            assertThat(lues.get(0).valeurs()).containsExactly("2026-11-01T12:00:00Z", "Soins infirmiers", "Usuelle",
                    "29.0", "false");
            assertThat(IndicateursDAttente.detail(faits, DATE, Map.of("niveau", "ETABLISSEMENT"),
                    PorteeDeLecture.toutLEtablissement())).hasSize(4);
        }

        @Test
        @DisplayName("au plus 501 demandes : l'appelant sait qu'il y en a trop")
        void plafond() {
            List<DemandeEnAttente> faits = new ArrayList<>();
            for (long rang = 0; rang < 600; rang++) {
                faits.add(demande(rang, rang, SOINS, jour("2026-11-01"), null, null));
            }
            assertThat(IndicateursDAttente.detail(faits, DATE, Map.of("niveau", "ETABLISSEMENT", "regroupement", ""),
                    PorteeDeLecture.toutLEtablissement())).hasSize(DetailOffert.LIGNES_AU_PLUS + 1);
        }

        @Test
        @DisplayName("US-618 : la durée détaille les demandes en cours à la date, ou servies dans la période")
        void detailDeLaDuree() {
            List<DemandeEnAttente> faits = List.of(demande(1, 1, SOINS, jour("2026-11-01"), null, null),
                    demande(2, 2, SOINS, jour("2026-10-01"), jour("2026-11-11"), null),
                    demande(3, 3, SOINS, jour("2026-09-01"), jour("2026-10-01"), null),
                    demande(4, 4, AIDE, jour("2026-11-02"), jour("2026-11-12"), null),
                    new DemandeEnAttente(new UUID(5602, 5), usager(5), AUTRE_EQUIPE, SAPA, SOINS, USUELLE,
                            jour("2026-11-05"), null, null, true));
            PorteeDeLecture siennes = PorteeDeLecture.equipes(Set.of(EQUIPE));
            Map<String, String> enCours = Map.of("niveau", "SERVICE", "regroupement", "Soins infirmiers",
                    "attente", "EN_COURS");
            Map<String, String> ecoulee = Map.of("niveau", "SERVICE", "regroupement", "Soins infirmiers",
                    "attente", "ECOULEE");

            assertThat(IndicateursDAttente.detailDeLaDuree(faits, DEBUT, DATE, enCours, siennes)).singleElement()
                    .satisfies(ligne -> assertThat(ligne.valeurs()).containsExactly("2026-11-01T12:00:00Z",
                            "Soins infirmiers", "Usuelle", "", "29.0"));
            assertThat(IndicateursDAttente.detailDeLaDuree(faits, DEBUT, DATE, enCours,
                    PorteeDeLecture.toutLEtablissement())).hasSize(2);
            assertThat(IndicateursDAttente.detailDeLaDuree(faits, DEBUT, DATE, ecoulee, siennes)).singleElement()
                    .satisfies(ligne -> {
                        assertThat(ligne.reference()).isEqualTo(new UUID(5602, 2).toString());
                        assertThat(ligne.valeurs()).containsExactly("2026-10-01T12:00:00Z", "Soins infirmiers",
                                "Usuelle", "2026-11-11T12:00:00Z", "41.0");
                    });
        }

        @Test
        @DisplayName("US-618 : une mesure de l'attente inconnue est refusée")
        void mesureInconnue() {
            assertThatThrownBy(() -> IndicateursDAttente.detailDeLaDuree(List.of(), DEBUT, DATE,
                    Map.of("niveau", "ETABLISSEMENT", "regroupement", "", "attente", "PREVUE"),
                    PorteeDeLecture.toutLEtablissement())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Mesure de l'attente inconnue");
        }

        @Test
        @DisplayName("un niveau inconnu est refusé")
        void niveauInconnu() {
            assertThatThrownBy(() -> IndicateursDAttente.detail(List.of(), DATE,
                    Map.of("niveau", "TERRITOIRE", "regroupement", ""), PorteeDeLecture.toutLEtablissement()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Niveau de regroupement inconnu");
        }

        @Test
        @DisplayName("le rapport des usagers en attente offre son détail par niveau et regroupement")
        void detailOffert() {
            DetailOffert offert = DetailsDesRapports.USAGERS_EN_ATTENTE;
            assertThat(offert.dimensions()).containsExactly("niveau", "regroupement");
            assertThat(offert.colonnes()).extracting(TypeRapport.ColonneRapport::nom).startsWith("usager", "equipe");
            assertThat(DetailsDesRapports.DUREE_ATTENTE.dimensions()).containsExactly("niveau", "regroupement", "attente");
            assertThat(TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE.fonctionnalite().nom())
                    .isEqualTo("usagersEnAttentePremierService");
        }
    }

    @Nested
    @DisplayName("Faits d'une demande")
    class Faits {

        @Test
        @DisplayName("une demande sans programme-service ne compte pas dans les programmes")
        void sansProgramme() {
            DemandeEnAttente sans = new DemandeEnAttente(new UUID(1, 1), usager(1), EQUIPE,
                    new Regroupement(null, null), SOINS, USUELLE, DATE, null, null, false);
            assertThat(sans.appartenances()).extracting(a -> a.niveau()).containsExactly(
                    NiveauDeRegroupement.ETABLISSEMENT, NiveauDeRegroupement.SERVICE, NiveauDeRegroupement.PRIORITE);
            assertThat(sans.programme().libelle()).isEmpty();
            assertThat(sans.attenteJusquAuPremierService()).isEmpty();
            assertThat(sans.servieEntre(DEBUT, DATE)).isFalse();
        }

        @Test
        @DisplayName("une demande nomme son usager, son équipe, son service, sa priorité et sa réception")
        void incomplete() {
            UUID id = new UUID(1, 1);
            Regroupement sansValeur = new Regroupement(null, "x");
            for (Runnable creation : List.<Runnable>of(
                    () -> new DemandeEnAttente(id, null, EQUIPE, SAPA, SOINS, USUELLE, DATE, null, null, false),
                    () -> new DemandeEnAttente(id, usager(1), null, SAPA, SOINS, USUELLE, DATE, null, null, false),
                    () -> new DemandeEnAttente(id, usager(1), EQUIPE, SAPA, null, USUELLE, DATE, null, null, false),
                    () -> new DemandeEnAttente(id, usager(1), EQUIPE, SAPA, sansValeur, USUELLE, DATE, null, null,
                            false),
                    () -> new DemandeEnAttente(id, usager(1), EQUIPE, SAPA, SOINS, null, DATE, null, null, false),
                    () -> new DemandeEnAttente(id, usager(1), EQUIPE, SAPA, SOINS, sansValeur, DATE, null, null,
                            false),
                    () -> new DemandeEnAttente(id, usager(1), EQUIPE, SAPA, SOINS, USUELLE, null, null, null, false))) {
                assertThatThrownBy(creation::run).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("Une demande en attente nomme son usager");
            }
            assertThat(servieAvant().servieEntre(DEBUT, DATE)).isFalse();
        }

        private DemandeEnAttente servieAvant() {
            return demande(9, 9, SOINS, DEBUT.minusSeconds(10), DATE, null);
        }
    }

    @Nested
    @DisplayName("Cibles de l'établissement")
    class Cibles {

        @Test
        @DisplayName("CE-08 : une nouvelle version remplace la précédente sur les jours qu'elle couvre, sans l'effacer")
        void versions() {
            CibleDIndicateur cinq = cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "5", "2026-01-01", null, jour("2026-01-01"));
            CibleDIndicateur trois = cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "3", "2026-06-01", "2026-12-31", jour("2026-02-01"));
            CiblesDeLEtablissement cibles = CiblesDeLEtablissement.de(List.of(cinq, trois));

            assertThat(cibles.enVigueur(IndicateurCible.USAGERS_EN_ATTENTE, PorteeDeCible.ETABLISSEMENT,
                    LocalDate.parse("2026-05-31"))).contains(cinq);
            assertThat(cibles.enVigueur(IndicateurCible.USAGERS_EN_ATTENTE, PorteeDeCible.ETABLISSEMENT,
                    LocalDate.parse("2026-06-01"))).contains(trois);
            assertThat(cibles.enVigueur(IndicateurCible.DUREE_DE_L_ATTENTE, PorteeDeCible.ETABLISSEMENT,
                    LocalDate.parse("2026-06-01"))).isEmpty();
            assertThat(cibles.versions()).containsExactly(trois, cinq);
            LocalDate juin = LocalDate.parse("2026-06-01");
            assertThat(cibles.etat(cinq, juin)).isEqualTo(CiblesDeLEtablissement.Etat.REMPLACEE);
            assertThat(cibles.etat(trois, juin)).isEqualTo(CiblesDeLEtablissement.Etat.EN_VIGUEUR);
            assertThat(cibles.etat(trois, LocalDate.parse("2026-05-01"))).isEqualTo(CiblesDeLEtablissement.Etat.A_VENIR);
            assertThat(cibles.etat(trois, LocalDate.parse("2027-01-01"))).isEqualTo(CiblesDeLEtablissement.Etat.ECHUE);
            assertThat(CiblesDeLEtablissement.de(null).versions()).isEmpty();
        }

        @Test
        @DisplayName("une version sans valeur laisse la cible à fixer")
        void aFixer() {
            CibleDIndicateur aFixer = cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, null, "2026-01-01", null, jour("2026-01-01"));
            EcartALaCible ecart = EcartALaCible.de(Optional.of(aFixer), Optional.of(BigDecimal.TEN));

            assertThat(ecart.statut()).isEqualTo(StatutALaCible.A_FIXER);
            assertThat(ecart.cellules()).containsExactly("NOMBRE", "", "", "A_FIXER");
            assertThat(aFixer.valeurFixee()).isEmpty();
            assertThat(aFixer.sourceEventuelle()).contains("Entente de gestion");
            assertThat(aFixer.validite().fin()).isEmpty();
            assertThat(aFixer.indicateur().unite()).isEqualTo(IndicateurCible.Unite.USAGERS);
            assertThat(IndicateurCible.DUREE_DE_L_ATTENTE.statistiques()).containsExactly(StatistiqueCiblee.MOYENNE,
                    StatistiqueCiblee.MEDIANE, StatistiqueCiblee.PERCENTILE_90);
            assertThat(aFixer.indicateur().rapport()).isEqualTo(TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE);
        }

        @Test
        @DisplayName("un écart nul atteint la cible; un nombre entier s'écrit sans décimale")
        void ecartNul() {
            CibleDIndicateur dix = cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "10.0", "2026-01-01", null, jour("2026-01-01"));
            assertThat(EcartALaCible.de(Optional.of(dix), Optional.of(new BigDecimal("1E+1"))).cellules())
                    .containsExactly("NOMBRE", "10", "0", "ATTEINTE");
        }

        @Test
        @DisplayName("CE-09 à CE-11 et refus de saisie")
        void refus() {
            assertThatThrownBy(() -> cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "-1", "2026-01-01", null, DATE))
                    .hasMessage("Une cible est un nombre positif ou nul, à une décimale au plus.");
            assertThatThrownBy(() -> cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "1.25", "2026-01-01", null, DATE))
                    .hasMessageContaining("une décimale au plus");
            assertThatThrownBy(() -> cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "100000", "2026-01-01", null, DATE))
                    .hasMessageContaining("positif ou nul");
            assertThatThrownBy(() -> cible(IndicateurCible.DUREE_DE_L_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "1", "2026-01-01", null, DATE))
                    .hasMessage("Cette statistique ne s'applique pas à cet indicateur.");
            assertThatThrownBy(() -> cible(IndicateurCible.USAGERS_EN_ATTENTE, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, "1", "2026-06-01", "2026-05-01", DATE))
                    .hasMessage("La fin de validité d'une cible ne précède pas son début.");
            assertThatThrownBy(() -> new CibleDIndicateur.Validite(null, null))
                    .hasMessage("Une cible vaut à partir d'un jour.");
            assertThatThrownBy(() -> new CibleDIndicateur.Declaration(" ", DATE)).hasMessageContaining("imputable");
            assertThatThrownBy(() -> new CibleDIndicateur.Declaration(null, DATE)).hasMessageContaining("imputable");
            assertThatThrownBy(() -> new CibleDIndicateur.Declaration("pilote", null)).hasMessageContaining("imputable");
            CibleDIndicateur.Validite validite = new CibleDIndicateur.Validite(JOUR, null);
            CibleDIndicateur.Declaration declaration = new CibleDIndicateur.Declaration("pilote", DATE);
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new CibleDIndicateur(id, ETABLISSEMENT, null, StatistiqueCiblee.NOMBRE,
                    PorteeDeCible.ETABLISSEMENT, null, validite, null, declaration))
                    .hasMessageContaining("nomme son indicateur");
            assertThatThrownBy(() -> new CibleDIndicateur(id, ETABLISSEMENT, IndicateurCible.USAGERS_EN_ATTENTE, null,
                    PorteeDeCible.ETABLISSEMENT, null, validite, null, declaration))
                    .hasMessageContaining("nomme son indicateur");
            assertThatThrownBy(() -> new CibleDIndicateur(id, ETABLISSEMENT, IndicateurCible.USAGERS_EN_ATTENTE,
                    StatistiqueCiblee.NOMBRE, null, null, validite, null, declaration))
                    .hasMessageContaining("nomme son indicateur");
            assertThatThrownBy(() -> new CibleDIndicateur(id, ETABLISSEMENT, IndicateurCible.USAGERS_EN_ATTENTE,
                    StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, null, validite, "x".repeat(201), declaration))
                    .hasMessage("La source d'une cible tient en 200 caractères.");
            assertThat(new CibleDIndicateur(id, ETABLISSEMENT, IndicateurCible.USAGERS_EN_ATTENTE,
                    StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, BigDecimal.ZERO, validite, "  ", declaration)
                    .sourceEventuelle()).isEmpty();
            assertThat(new CibleDIndicateur(id, ETABLISSEMENT, IndicateurCible.USAGERS_EN_ATTENTE,
                    StatistiqueCiblee.NOMBRE, PorteeDeCible.ETABLISSEMENT, BigDecimal.ONE, validite, null, declaration)
                    .sourceEventuelle()).isEmpty();
        }

        @Test
        @DisplayName("la portée d'une cible nomme sa valeur, sauf pour l'établissement")
        void portee() {
            assertThatThrownBy(() -> new PorteeDeCible(null, null)).hasMessageContaining("précise sa portée");
            assertThatThrownBy(() -> new PorteeDeCible(NiveauDeRegroupement.SERVICE, null))
                    .hasMessageContaining("nomme sa valeur");
            assertThatThrownBy(() -> new PorteeDeCible(NiveauDeRegroupement.ETABLISSEMENT, valeur(1)))
                    .hasMessageContaining("nomme sa valeur");
            assertThat(new PorteeDeCible(NiveauDeRegroupement.PRIORITE, valeur(1)).valeurEventuelle()).contains(valeur(1));
            assertThat(PorteeDeCible.ETABLISSEMENT.valeurEventuelle()).isEmpty();
            assertThat(NiveauDeRegroupement.ETABLISSEMENT.referentiel()).isEmpty();
            assertThat(NiveauDeRegroupement.PROGRAMME.referentiel()).contains("programme");
            assertThat(NiveauDeRegroupement.SERVICE.referentiel()).contains("service-offert");
            assertThat(NiveauDeRegroupement.PRIORITE.referentiel()).contains("priorite-de-demande");
        }
    }
}
