package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critère 19.13 (ADR-0128) — contrôle de qualité et rapprochement d'un fichier de démarrage, ligne par ligne, sans
 * aucune écriture.
 */
@DisplayName("Contrôle du démarrage (critère 19.13, ADR-0128)")
class ControleDuDemarrageTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 26);
    private static final String LOUISE = "TREL48031212";
    private static final String ROBERT = "GAGR52110518";
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe AUTRE_EQUIPE = new IdentifiantEquipe(UUID.randomUUID());

    private Registre registre;
    private ControleDuDemarrage controle;

    @BeforeEach
    void preparer() {
        registre = new Registre();
        controle = new ControleDuDemarrage(registre, AUJOURDHUI);
    }

    /** Le registre de l'établissement, tenu en mémoire. */
    private static final class Registre implements ConnaissancesDuDemarrage {
        private final Map<String, Usager> usagers = new HashMap<>();
        private final Map<IdentifiantUsager, EpisodeSuivi> suivis = new HashMap<>();
        private final Set<IdentifiantUsager> archives = new HashSet<>();
        private boolean telesuiviOffert = true;

        Usager inscrire(String nam, String nom, String telephone) {
            Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, "Louise",
                    LocalDate.of(1948, 3, 12), telephone, null), SourceUsager.SAISIE_MANUELLE, Instant.EPOCH, "test");
            usagers.put(nam, usager);
            return usager;
        }

        void ouvrir(Usager usager, String protocole, int version, IdentifiantEquipe equipe) {
            suivis.put(usager.identifiant(), EpisodeSuivi.activer(new OuvertureEpisode(usager.identifiant(), ICI,
                    protocole, version, equipe), Instant.EPOCH, "test"));
        }

        @Override
        public Optional<Usager> usager(NumeroAssuranceMaladie nam) {
            return Optional.ofNullable(usagers.get(nam.valeur()));
        }

        @Override
        public Optional<EpisodeSuivi> suiviOuvert(IdentifiantUsager usager) {
            return Optional.ofNullable(suivis.get(usager));
        }

        @Override
        public boolean estArchive(IdentifiantUsager usager) {
            return archives.contains(usager);
        }

        @Override
        public boolean telesuiviOffert() {
            return telesuiviOffert;
        }

        @Override
        public boolean protocolePublie(String code, int version) {
            return "INSUF-CARD".equals(code) && version == 2;
        }

        @Override
        public boolean equipeActive(IdentifiantEquipe equipe) {
            return EQUIPE.equals(equipe) || AUTRE_EQUIPE.equals(equipe);
        }
    }

    private static Map<String, String> louise() {
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("nam", LOUISE);
        champs.put("nom", "Tremblay");
        champs.put("prenom", "Louise");
        champs.put("date_de_naissance", "1948-03-12");
        champs.put("telephone", "418-555-0148");
        return champs;
    }

    private static Map<String, String> avecSuivi(Map<String, String> champs, String version, String equipe) {
        champs.put("protocole", "INSUF-CARD");
        champs.put("version_protocole", version);
        champs.put("equipe", equipe);
        return champs;
    }

    private static Map<String, String> avec(Map<String, String> champs, String colonne, String valeur) {
        champs.put(colonne, valeur);
        return champs;
    }

    @SafeVarargs
    private static FichierDeDemarrage fichier(Map<String, String>... lignes) {
        List<FichierDeDemarrage.Ligne> lues = new ArrayList<>();
        for (int rang = 0; rang < lignes.length; rang++) {
            lues.add(new FichierDeDemarrage.Ligne(rang + 2, lignes[rang]));
        }
        return new FichierDeDemarrage("demarrage.csv", "e3b0", lues);
    }

    private LigneControlee une(Map<String, String> champs) {
        return controle.controler(fichier(champs)).getFirst();
    }

    @Nested
    @DisplayName("Forme du fichier, refusée en entier")
    class Forme {

        @Test
        @DisplayName("sans ligne de données, avec une colonne inconnue ou sans colonne requise : refusé")
        void refus() {
            assertThatThrownBy(() -> new FichierDeDemarrage("f.csv", "x", List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune ligne");
            assertThatThrownBy(() -> fichier(avec(louise(), "adresse", "1 rue Saint-Jean")))
                    .hasMessage("La colonne « adresse » n'est pas du format de démarrage : retirez-la ou renommez-la "
                            + "selon le gabarit.");
            Map<String, String> sansNaissance = louise();
            sansNaissance.remove("date_de_naissance");
            assertThatThrownBy(() -> fichier(sansNaissance))
                    .hasMessage("La colonne requise « date_de_naissance » est absente de l'en-tête.");
        }

        @Test
        @DisplayName("au-delà de 5 000 lignes, la reprise se découpe en lots")
        void tropLong() {
            List<FichierDeDemarrage.Ligne> lignes = IntStream.range(0, FichierDeDemarrage.LIGNES_MAXIMUM + 1)
                    .mapToObj(rang -> new FichierDeDemarrage.Ligne(rang + 2, louise())).toList();
            assertThatThrownBy(() -> new FichierDeDemarrage("f.csv", "x", lignes))
                    .hasMessage("Le fichier compte 5001 lignes : découpez la reprise en lots de 5000 lignes au plus.");
            assertThat(new FichierDeDemarrage("f.csv", "x", lignes.subList(0, 5000)).lignes()).hasSize(5000);
        }

        @Test
        @DisplayName("le gabarit documente chaque colonne, dans l'ordre, et son exemple est une identité valide")
        void gabarit() {
            assertThat(ColonneDeDemarrage.entete()).containsExactly("nam", "nom", "prenom", "date_de_naissance",
                    "telephone", "courriel", "protocole", "version_protocole", "equipe");
            assertThat(ColonneDeDemarrage.values()).filteredOn(ColonneDeDemarrage::estRequise)
                    .extracting(ColonneDeDemarrage::nom).containsExactly("nam", "nom", "prenom", "date_de_naissance");
            assertThat(ColonneDeDemarrage.parNom("equipe")).contains(ColonneDeDemarrage.EQUIPE);
            assertThat(ColonneDeDemarrage.parNom("adresse")).isEmpty();
            Map<String, String> exemple = new LinkedHashMap<>();
            IntStream.range(0, ColonneDeDemarrage.entete().size()).forEach(rang -> exemple.put(
                    ColonneDeDemarrage.entete().get(rang), ColonneDeDemarrage.ligneDExemple().get(rang)));
            assertThat(une(exemple).issue()).isEqualTo(IssueDeLigne.NOUVEL_USAGER);
        }

        @Test
        @DisplayName("une cellule blanche vaut absence, les espaces autour sont retirés")
        void cellules() {
            FichierDeDemarrage.Ligne ligne = new FichierDeDemarrage.Ligne(2, avec(louise(), "courriel", "  "));
            assertThat(ligne.valeur(ColonneDeDemarrage.COURRIEL)).isNull();
            assertThat(ligne.valeur(ColonneDeDemarrage.PROTOCOLE)).isNull();
            assertThat(new FichierDeDemarrage.Ligne(2, avec(louise(), "nom", " Côté ")).valeur(ColonneDeDemarrage.NOM))
                    .isEqualTo("Côté");
        }
    }

    @Nested
    @DisplayName("Contrôles de qualité, ligne par ligne")
    class Qualite {

        @Test
        @DisplayName("champ requis vide, NAM invalide, champ trop long : la ligne seule est refusée, avec son numéro")
        void identite() {
            Map<String, String> sansPrenom = avec(louise(), "prenom", "");
            Map<String, String> namFaux = avec(louise(), "nam", "TREL48031213");
            namFaux.put("nam", "TREL48031213");
            List<LigneControlee> lignes = controle.controler(fichier(sansPrenom, namFaux,
                    avec(louise(), "nom", "x".repeat(121)), avec(louise(), "courriel", "x".repeat(255))));

            assertThat(lignes).extracting(LigneControlee::numero).containsExactly(2, 3, 4, 5);
            assertThat(lignes).allSatisfy(ligne -> {
                assertThat(ligne.issue()).isEqualTo(IssueDeLigne.REFUSEE);
                assertThat(ligne.suivi()).isEqualTo(IssueDuSuivi.AUCUN);
                assertThat(ligne.identite()).isNull();
                assertThat(ligne.usager()).isNull();
            });
            assertThat(lignes).extracting(LigneControlee::raison).containsExactly(
                    "Le champ requis « prenom » est vide.",
                    "Le chiffre de contrôle du numéro d'assurance maladie est invalide.",
                    "Le champ « nom » dépasse 120 caractères.",
                    "Le champ « courriel » dépasse 254 caractères.");
            assertThat(une(avec(louise(), "telephone", "4".repeat(40))).issue()).isEqualTo(IssueDeLigne.NOUVEL_USAGER);
        }

        @Test
        @DisplayName("date de naissance : AAAA-MM-JJ, réelle, et non future")
        void dates() {
            assertThat(une(avec(louise(), "date_de_naissance", "12/03/1948")).raison())
                    .isEqualTo("Date de naissance illisible : « 12/03/1948 ». Attendu : AAAA-MM-JJ.");
            assertThat(une(avec(louise(), "date_de_naissance", "1948-02-30")).raison())
                    .isEqualTo("Date de naissance illisible : « 1948-02-30 ». Attendu : AAAA-MM-JJ.");
            assertThat(une(avec(louise(), "date_de_naissance", "2026-11-27")).raison())
                    .isEqualTo("La date de naissance 2026-11-27 est postérieure à aujourd'hui.");
            assertThat(une(avec(louise(), "date_de_naissance", "2026-11-26")).issue())
                    .isEqualTo(IssueDeLigne.NOUVEL_USAGER);
        }

        @Test
        @DisplayName("un même NAM deux fois : la seconde ligne est refusée et nomme la première, séparateurs compris")
        void doublons() {
            Map<String, String> robert = avec(avec(louise(), "nam", ROBERT), "nom", "Gagnon");
            List<LigneControlee> lignes = controle.controler(fichier(avecSuivi(louise(), "9", EQUIPE.toString()),
                    robert, avec(louise(), "nam", "trel 4803 1212")));

            assertThat(lignes.get(0).raison()).contains("n'est pas publié");
            assertThat(lignes.get(1).issue()).isEqualTo(IssueDeLigne.NOUVEL_USAGER);
            assertThat(lignes.get(2).issue()).isEqualTo(IssueDeLigne.REFUSEE);
            assertThat(lignes.get(2).raison())
                    .isEqualTo("Ce numéro d'assurance maladie figure déjà à la ligne 2 du fichier.");
        }

        @Test
        @DisplayName("ADR-0166 : une équipe sans protocole demande une prise en charge, sans télésurveillance")
        void priseEnCharge() {
            LigneControlee ligne = une(avec(louise(), "equipe", EQUIPE.toString()));

            assertThat(ligne.issue()).isEqualTo(IssueDeLigne.NOUVEL_USAGER);
            assertThat(ligne.suivi()).isEqualTo(IssueDuSuivi.OUVERTURE);
            assertThat(ligne.suiviDemande()).isEqualTo(new LigneControlee.SuiviDemande(null, EQUIPE));
            assertThat(ligne.suiviDemande().protocoleDuSuivi()).isEmpty();
            String inconnue = UUID.randomUUID().toString();
            assertThat(une(avec(louise(), "equipe", inconnue)).raison())
                    .isEqualTo("L'équipe « " + inconnue + " » n'existe pas dans l'établissement, ou n'est plus active.");
        }

        @Test
        @DisplayName("ADR-0166 : sans télésurveillance offerte, une ligne ne demande pas de protocole")
        void telesuiviNonOffert() {
            registre.telesuiviOffert = false;

            assertThat(une(avecSuivi(louise(), "2", EQUIPE.toString())).raison())
                    .startsWith("La télésurveillance n'est pas offerte à l'établissement");
            assertThat(une(avec(louise(), "equipe", EQUIPE.toString())).suivi()).isEqualTo(IssueDuSuivi.OUVERTURE);
        }

        @Test
        @DisplayName("suivi : complet, protocole publié, équipe active désignée par son identifiant")
        void suivi() {
            assertThat(une(avec(louise(), "version_protocole", "2")).raison())
                    .isEqualTo("Une version est donnée sans protocole : le suivi demandé est incomplet.");
            assertThat(une(avecSuivi(louise(), "", EQUIPE.toString())).raison())
                    .isEqualTo("Un suivi demande la version de son protocole et son équipe responsable.");
            assertThat(une(avecSuivi(louise(), "2", "")).raison()).contains("équipe responsable");
            assertThat(une(avecSuivi(louise(), "deux", EQUIPE.toString())).raison())
                    .isEqualTo("La version du protocole est un entier positif : « deux » ne l'est pas.");
            assertThat(une(avecSuivi(louise(), "0", EQUIPE.toString())).raison()).contains("« 0 »");
            assertThat(une(avecSuivi(louise(), "2", "soins-a-domicile")).raison())
                    .isEqualTo("L'équipe responsable se désigne par son identifiant (UUID) : « soins-a-domicile » n'en "
                            + "est pas un.");
            assertThat(une(avecSuivi(louise(), "3", EQUIPE.toString())).raison())
                    .isEqualTo("Le protocole « INSUF-CARD » n'est pas publié en version 3 pour l'établissement.");
            String inconnue = UUID.randomUUID().toString();
            assertThat(une(avecSuivi(louise(), "2", inconnue)).raison())
                    .isEqualTo("L'équipe « " + inconnue + " » n'existe pas dans l'établissement, ou n'est plus active.");
        }
    }

    @Nested
    @DisplayName("Rapprochement avec le registre")
    class Rapprochement {

        @Test
        @DisplayName("NOUVEAU : la fiche sera créée, et le suivi demandé ouvert")
        void nouveau() {
            LigneControlee ligne = une(avecSuivi(louise(), "2", EQUIPE.toString()));

            assertThat(ligne.issue()).isEqualTo(IssueDeLigne.NOUVEL_USAGER);
            assertThat(ligne.suivi()).isEqualTo(IssueDuSuivi.OUVERTURE);
            assertThat(ligne.identite().nam().valeur()).isEqualTo(LOUISE);
            assertThat(ligne.suiviDemande())
                    .isEqualTo(new LigneControlee.SuiviDemande(new ProtocoleDuSuivi("INSUF-CARD", 2), EQUIPE));
            assertThat(ligne.usager()).isNull();
            assertThat(ligne.raison()).isNull();
            assertThat(une(louise()).suivi()).isEqualTo(IssueDuSuivi.AUCUN);
        }

        @Test
        @DisplayName("IDENTIQUE : rien n'est réécrit; le suivi s'ouvre s'il n'y en a pas, n'est pas rouvert s'il est là")
        void identique() {
            Usager louise = registre.inscrire(LOUISE, "Tremblay", "418-555-0148");

            LigneControlee sansSuivi = une(louise());
            assertThat(sansSuivi.issue()).isEqualTo(IssueDeLigne.USAGER_EXISTANT);
            assertThat(sansSuivi.suivi()).isEqualTo(IssueDuSuivi.AUCUN);
            assertThat(sansSuivi.usager()).isEqualTo(louise.identifiant());
            assertThat(une(avecSuivi(louise(), "2", EQUIPE.toString())).suivi()).isEqualTo(IssueDuSuivi.OUVERTURE);

            registre.ouvrir(louise, "INSUF-CARD", 2, EQUIPE);
            LigneControlee rejouee = une(avecSuivi(louise(), "2", EQUIPE.toString()));
            assertThat(rejouee.issue()).isEqualTo(IssueDeLigne.USAGER_EXISTANT);
            assertThat(rejouee.suivi()).isEqualTo(IssueDuSuivi.DEJA_OUVERT);
            assertThat(une(louise()).suivi()).isEqualTo(IssueDuSuivi.AUCUN);
        }

        @Test
        @DisplayName("DIVERGENT : la fiche n'est jamais écrasée; la ligne est à trancher, avec les champs qui diffèrent")
        void divergent() {
            Usager louise = registre.inscrire(LOUISE, "Tremblay-Côté", "418-555-0000");

            LigneControlee ligne = une(avecSuivi(louise(), "2", EQUIPE.toString()));

            assertThat(ligne.issue()).isEqualTo(IssueDeLigne.A_TRANCHER);
            assertThat(ligne.suivi()).isEqualTo(IssueDuSuivi.AUCUN);
            assertThat(ligne.usager()).isEqualTo(louise.identifiant());
            assertThat(ligne.ecarts()).containsExactly("nom", "telephone");
            assertThat(ligne.raison()).isEqualTo("La fiche du registre diffère du fichier : tranchez au registre avant "
                    + "de rejouer la ligne.");
        }

        @Test
        @DisplayName("un autre suivi ouvert — autre protocole, version ou équipe, ou sans équipe : à trancher")
        void autreSuivi() {
            Usager louise = registre.inscrire(LOUISE, "Tremblay", "418-555-0148");
            String attendu = "Un autre suivi est déjà ouvert pour cette personne : clôturez-le ou corrigez la ligne.";

            for (Object[] ouvert : List.of(new Object[] {"POST-OP", 2, EQUIPE}, new Object[] {"INSUF-CARD", 1, EQUIPE},
                    new Object[] {"INSUF-CARD", 2, AUTRE_EQUIPE}, new Object[] {"INSUF-CARD", 2, null})) {
                registre.ouvrir(louise, (String) ouvert[0], (int) ouvert[1], (IdentifiantEquipe) ouvert[2]);
                LigneControlee ligne = une(avecSuivi(louise(), "2", EQUIPE.toString()));
                assertThat(ligne.issue()).isEqualTo(IssueDeLigne.A_TRANCHER);
                assertThat(ligne.raison()).isEqualTo(attendu);
            }
        }

        @Test
        @DisplayName("un dossier archivé ne reçoit aucun suivi; sans suivi demandé, la personne est simplement retrouvée")
        void archive() {
            Usager louise = registre.inscrire(LOUISE, "Tremblay", "418-555-0148");
            registre.archives.add(louise.identifiant());

            LigneControlee ligne = une(avecSuivi(louise(), "2", EQUIPE.toString()));
            assertThat(ligne.issue()).isEqualTo(IssueDeLigne.REFUSEE);
            assertThat(ligne.usager()).isEqualTo(louise.identifiant());
            assertThat(ligne.raison()).contains("archivé");
            assertThat(une(louise()).issue()).isEqualTo(IssueDeLigne.USAGER_EXISTANT);
        }
    }

    @Nested
    @DisplayName("Rapport")
    class Rapport {

        @Test
        @DisplayName("les comptes résument les lignes; une ligne garde la fiche désignée et ses écarts")
        void comptes() {
            Usager robert = registre.inscrire(ROBERT, "Gagnon", null);
            registre.ouvrir(robert, "INSUF-CARD", 2, EQUIPE);
            Map<String, String> robertLigne = avecSuivi(avec(avec(avec(louise(), "nam", ROBERT), "nom", "Gagnon"),
                    "telephone", ""), "2", EQUIPE.toString());
            List<LigneControlee> lignes = controle.controler(fichier(avecSuivi(louise(), "2", EQUIPE.toString()),
                    robertLigne, avec(louise(), "nom", "")));
            IdentifiantUsager creee = new IdentifiantUsager(UUID.randomUUID());
            RapportDeDemarrage rapport = new RapportDeDemarrage(UUID.randomUUID(), ICI, "admin", Instant.EPOCH,
                    "demarrage.csv", "e3b0", false, List.of(RapportDeDemarrage.ligne(lignes.get(0), creee),
                    RapportDeDemarrage.ligne(lignes.get(1), robert.identifiant()),
                    RapportDeDemarrage.ligne(lignes.get(2), null)));

            assertThat(rapport.comptes()).isEqualTo(new RapportDeDemarrage.Comptes(3, 1, 1, 0, 1, 1, 1));
            assertThat(rapport.lignes().getFirst().usager()).isEqualTo(creee);
            assertThat(new DepotRapportsDeDemarrage.Resume(rapport.identifiant(), "admin", Instant.EPOCH,
                    "demarrage.csv", "e3b0", rapport.comptes()).comptes().lues()).isEqualTo(3);
            assertThat(new RapportDeDemarrage.Ligne(2, IssueDeLigne.REFUSEE, IssueDuSuivi.AUCUN, null, "x", null)
                    .ecarts()).isEmpty();
            assertThat(new LigneControlee(2, IssueDeLigne.REFUSEE, IssueDuSuivi.AUCUN, null, null, null, "x", null)
                    .ecarts()).isEmpty();
        }
    }
}
