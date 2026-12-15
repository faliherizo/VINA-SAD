package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.identite.PolitiquesParParametres;
import ca.vinaitsolution.telesoin.application.interfacage.EchangesDInterfaceAuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.facturation.ChampDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.LectureDeGrille;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.PairesDeSeparationDeBase;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-627 — le paramétrage de base conforme : chaque valeur livrée pour un critère où l'organisme décide, telle que
 * le document {@code parametrage-de-base.md} la cite, et le moyen qu'a l'établissement de la changer lui-même.
 *
 * <p>Un écart entre ce document et le code se voit ici : changer une valeur de base, c'est changer ce test et le
 * document dans le même changement.
 */
@DisplayName("Paramétrage de base conforme (US-627)")
class ParametrageDeBaseTest {

    private static final String ADMINISTRATION = "Administration de l'établissement";

    private final ConfigurationModules modules = new ConfigurationModules();
    private final ConfigurationReferentiels referentiels = new ConfigurationReferentiels();

    private static ChampDeConfiguration champ(DescripteurDeModule module, String cle) {
        return module.parametres().champ(cle).orElseThrow();
    }

    private static ModeleDeRole role(Role role) {
        return ConfigurationRoles.modeles().stream().filter(modele -> modele.roleDeDepart() == role).findFirst()
                .orElseThrow();
    }

    private static Map<String, Map<String, String>> attributsDesSemences(TypeDeReferentiel type) {
        return type.semence().stream().collect(Collectors.toMap(SemenceDeValeur::code, SemenceDeValeur::attributs));
    }

    private static Properties libelles(String langue) throws Exception {
        Properties proprietes = new Properties();
        try (InputStream flux = ParametrageDeBaseTest.class.getResourceAsStream("/i18n/interface_" + langue
                + ".properties")) {
            proprietes.load(new java.io.InputStreamReader(flux, StandardCharsets.UTF_8));
        }
        return proprietes;
    }

    @Test
    @DisplayName("1.2 — « usager » en français, « patient » en anglais, mêmes clés; l'administration surcharge les libellés")
    void terminologie() throws Exception {
        Properties francais = libelles("fr");
        Properties anglais = libelles("en");

        assertThat(francais.getProperty("navigation.suivi.registre-usagers.libelle")).isEqualTo("Usagers");
        assertThat(anglais.getProperty("navigation.suivi.registre-usagers.libelle")).isEqualTo("Patients");
        assertThat(anglais.keySet()).as("chaque libellé livré l'est dans les deux langues")
                .isEqualTo(francais.keySet());
        assertThat(role(Role.ROLE_TS_ADMINISTRATION).permissions()).contains("plateforme.libelles.administrer");
    }

    @Test
    @DisplayName("9.1 — format TFP1 par défaut; la grille d'exemple livrée se lit sans refus; les formats se règlent")
    void facturation() throws Exception {
        DescriptionDeFormat tfp1 = DescriptionDeFormat.tfp1();
        assertThat(tfp1.colonnes()).containsOnlyKeys(ChampDeFacture.NAM, ChampDeFacture.DATE, ChampDeFacture.SERVICE,
                ChampDeFacture.QUANTITE, ChampDeFacture.MONTANT);

        IdentifiantValeur aide = new IdentifiantValeur(UUID.randomUUID());
        String exemple = Files.readString(Path.of("../../outils/parametrage-de-base/grille-tarifaire-exemple.csv"));
        LectureDeGrille.Lecture lue = LectureDeGrille.lire(exemple, Map.of("ENTENTE-EXEMPLE",
                new LectureDeGrille.EntenteConnue(UUID.randomUUID(), Set.of(aide))), Map.of("AIDE_A_DOMICILE", aide));

        assertThat(lue.refus()).isEmpty();
        assertThat(lue.lignes()).hasSize(2);
        assertThat(lue.estApplicable()).isTrue();
        assertThat(role(Role.ROLE_TS_PILOTAGE).permissions()).contains("facturation.formats.administrer",
                "facturation.factures.rapprocher");
    }

    @Test
    @DisplayName("16.7 — un accès de soutien dure 8 h au plus (1 à 72); l'administration seule le décide")
    void soutien() {
        ChampDeConfiguration plafond = champ(modules.modulePlateforme(), "soutienDureeMaximaleHeures");

        assertThat(plafond.defaut()).isEqualTo("8");
        assertThat(plafond.minimum()).isEqualTo(1L);
        assertThat(plafond.maximum()).isEqualTo(72L);
        assertThat(ConfigurationRoles.modeles()).filteredOn(modele -> modele.permissions()
                        .contains("plateforme.soutien.decider")).extracting(ModeleDeRole::libelle)
                .containsExactly(ADMINISTRATION);
        assertThat(role(Role.ROLE_TS_ADMINISTRATION).permissions()).contains("plateforme.parametres.administrer");
    }

    @Test
    @DisplayName("16.12 — la liste livrée des textes libres anonymise tout ce qu'une personne saisit")
    void textesLibres() throws Exception {
        List<String[]> lignes = Files.readAllLines(Path.of("../../outils/anonymisation/textes-libres.conf")).stream()
                .map(String::strip).filter(ligne -> !ligne.isEmpty() && !ligne.startsWith("#"))
                .map(ligne -> ligne.split("\\s+")).toList();

        assertThat(lignes).hasSizeGreaterThan(50).allSatisfy(ligne -> {
            assertThat(ligne).hasSize(3);
            assertThat(ligne[2]).isIn("texte", "vide");
        });
        assertThat(lignes).extracting(ligne -> ligne[0] + "." + ligne[1]).contains("note_intervention.resume",
                "note_intervention_addenda.texte", "message.contenu", "synthese_clinique.resume",
                "sante_consultation.constat", "demande_service.objet").doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("16.13 et 18.13 — les échanges d'interface vont aux deux journaux par défaut, réglable par établissement")
    void deuxJournaux() {
        ChampDeConfiguration reglage = champ(modules.moduleInterfaces(), EchangesDInterfaceAuJournal.PARAMETRE);

        assertThat(reglage.defaut()).isEqualTo("true");
    }

    @Test
    @DisplayName("16.18 — cinq finalités semées : la recherche exige un accord, les autres s'appliquent sauf opposition")
    void finalites() {
        TypeDeReferentiel finalites = referentiels.finaliteDeConsentement();
        Map<String, Map<String, String>> semees = attributsDesSemences(finalites);
        String exige = FinaliteDeConsentement.ATTRIBUT_CONSENTEMENT_EXIGE;

        assertThat(semees).containsOnlyKeys("COMMUNICATIONS", "PORTAIL", "RECHERCHE", "OBJETS_CONNECTES",
                "PARTENAIRES");
        assertThat(semees.get("RECHERCHE")).containsEntry(exige, "true");
        assertThat(semees).allSatisfy((code, attributs) -> assertThat(attributs.get(exige))
                .isEqualTo(code.equals("RECHERCHE") ? "true" : "false"));
        assertThat(finalites.attributs().champ(exige).orElseThrow().defaut())
                .as("une finalité ajoutée sans se prononcer exige un accord").isEqualTo("true");
        assertThat(role(Role.ROLE_TS_ADMINISTRATION).permissions()).contains("referentiel.referentiels.administrer");
    }

    @Test
    @DisplayName("16.19 — calendrier semé sans durée : rien ne se détruit avant les durées de l'organisme, ni sans approbation")
    void conservation() {
        TypeDeReferentiel categories = referentiels.categorieDeConservation();
        DescripteurDeModule conservation = modules.moduleConservation();

        assertThat(attributsDesSemences(categories)).containsOnlyKeys("DOSSIER_USAGER", "JOURNAL_UTILISATION");
        assertThat(categories.attributs().champ(CategorieDeConservation.ATTRIBUT_OBJET).orElseThrow().defaut())
                .isEqualTo(CategorieDeConservation.AUCUN_OBJET);
        assertThat(champ(conservation, ReglesDArchivage.PARAMETRE_DUREE).defaut()).isEqualTo("0");
        assertThat(champ(conservation, ReglesDArchivage.PARAMETRE_LIEU).defaut())
                .isEqualTo(ReglesDArchivage.LIEU_NON_DECLARE);
        assertThat(role(Role.ROLE_TS_ADMINISTRATION).permissions()).contains("conservation.calendrier.administrer",
                "conservation.epurations.proposer", "conservation.epurations.approuver");
    }

    @Test
    @DisplayName("18.6 — politique d'authentification de base : verrou après 5 échecs, 15 min; inactivité 30 min")
    void authentification() {
        Map<String, String> defauts = PolitiquesParParametres.champs().stream()
                .collect(Collectors.toMap(ChampDeConfiguration::cle, ChampDeConfiguration::defaut));

        assertThat(defauts).containsEntry(PolitiquesParParametres.VERROUILLAGE_APRES_ECHECS, "5")
                .containsEntry(PolitiquesParParametres.VERROUILLAGE_DUREE_MINUTES, "15")
                .containsEntry(PolitiquesParParametres.INACTIVITE_MINUTES, "30")
                .containsEntry(PolitiquesParParametres.REAUTHENTIFICATION_MINUTES, "15")
                .containsEntry(PolitiquesParParametres.REVALIDATION_MINUTES, "240")
                .containsEntry(PolitiquesParParametres.LIAISON_PREPAREE_JOURS, "30")
                .containsEntry(PolitiquesParParametres.CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE, "false");
        assertThat(champ(modules.moduleIdentite(), PolitiquesParParametres.INACTIVITE_MINUTES)).isNotNull();
    }

    @Test
    @DisplayName("18.8 — les paires de base nomment des permissions déclarées, et aucun rôle de départ ne les réunit")
    void pairesDeBase() throws Exception {
        Set<String> declarees = new HashSet<>();
        for (Method methode : ConfigurationModules.class.getMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class && methode.getParameterCount() == 0) {
                declarees.addAll(((DescripteurDeModule) methode.invoke(modules)).permissions());
            }
        }

        assertThat(PairesDeSeparationDeBase.PAIRES).hasSize(2).allSatisfy(paire -> {
            assertThat(declarees).contains(paire.une(), paire.autre());
            assertThat(paire.motif()).startsWith("Paramétrage de base (critère 18.8)");
            assertThat(ConfigurationRoles.modeles()).noneMatch(modele -> reunit(modele, paire));
        });
        assertThat(role(Role.ROLE_TS_ADMINISTRATION).permissions()).contains("identite.roles.administrer");
    }

    private static boolean reunit(ModeleDeRole modele, Paire paire) {
        return modele.permissions().contains(paire.une()) && modele.permissions().contains(paire.autre());
    }

    @Test
    @DisplayName("20.2 et 22.1 — scellement des archives par la signature interne tant que l'installation ne nomme pas VinaSign")
    void signatureDesArchives() throws Exception {
        String configuration;
        try (InputStream flux = ParametrageDeBaseTest.class.getResourceAsStream("/application.yml")) {
            configuration = new String(flux.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(configuration).contains("fournisseur: ${TELESOIN_SIGNATURE_FOURNISSEUR:interne}");
    }

    @Test
    @DisplayName("20.2, 22.1, 4.8, 7.6 (US-636) — chaque voie de signature vaut « plateforme » : l'installation décide, "
            + "l'établissement bascule à « interne » ou « vinasign » par paramètre")
    void voiesDeSignature() {
        DescripteurDeModule plateforme = modules.modulePlateforme();

        for (String parametre : List.of("signatureFournisseur", "signaturePersonnelleFournisseur",
                "signatureSurPlaceFournisseur")) {
            assertThat(champ(plateforme, parametre).defaut()).isEqualTo("plateforme");
            assertThat(champ(plateforme, parametre).choix()).containsExactly("plateforme", "interne", "vinasign");
        }
    }

    @Test
    @DisplayName("4.8 (US-653) — l'horodatage recommandé par l'analyse : plan, addenda et export si l'autorité répond; "
            + "note, formulaire et signature de l'usager, la signature seule")
    void horodatageDesDocuments() {
        DescripteurDeModule plateforme = modules.modulePlateforme();

        for (String parametre : List.of("horodatageVersionDePlan", "horodatageAddendaDeNote",
                "horodatageManifesteDExport")) {
            assertThat(champ(plateforme, parametre).defaut()).isEqualTo("si-offert");
        }
        for (String parametre : List.of("horodatageNoteDIntervention", "horodatageFicheDeFormulaire",
                "horodatageConfirmationDeService")) {
            assertThat(champ(plateforme, parametre).defaut()).isEqualTo("non-requis");
        }
    }

    @Test
    @DisplayName("19.7 (US-637) — un dossier fusionné mène au dossier conservé par défaut; la vue regroupée se retient "
            + "par paramètre du module « usager »")
    void presentationDesDossiersFusionnes() {
        ChampDeConfiguration presentation = champ(modules.moduleUsager(), "presentationDesDossiersFusionnes");

        assertThat(presentation.defaut()).isEqualTo("redirection");
        assertThat(presentation.choix()).containsExactly("redirection", "vue-regroupee");
    }

    @Test
    @DisplayName("DYN-05 (US-642) — l'invitation au portail de l'usager vaut 72 h par défaut, d'une heure à une "
            + "semaine, par paramètre du module « usager »")
    void dureeDeLInvitationAuPortail() {
        ChampDeConfiguration duree = champ(modules.moduleUsager(), "dureeDeLInvitationAuPortailEnHeures");

        assertThat(duree.defaut()).isEqualTo("72");
        assertThat(duree.minimum()).isEqualTo(1L);
        assertThat(duree.maximum()).isEqualTo(168L);
    }

    @Test
    @DisplayName("DYN-05 (US-650) — une demande d'accès au portail non traitée s'efface après 30 jours par défaut, "
            + "d'un jour à un an, par paramètre du module « usager »")
    void delaiDesDemandesDAcces() {
        ChampDeConfiguration delai = champ(modules.moduleUsager(), "delaiDesDemandesDAccesEnJours");

        assertThat(delai.defaut()).isEqualTo("30");
        assertThat(delai.minimum()).isEqualTo(1L);
        assertThat(delai.maximum()).isEqualTo(365L);
    }

    @Test
    @DisplayName("DYN-05 (US-643) — le second facteur à l'activation du compte du portail est proposé par défaut, ou "
            + "imposé, par paramètre du module « usager »")
    void secondFacteurDeLUsager() {
        ChampDeConfiguration secondFacteur = champ(modules.moduleUsager(), "secondFacteurDeLUsager");

        assertThat(secondFacteur.defaut()).isEqualTo("propose");
        assertThat(secondFacteur.choix()).containsExactly("propose", "impose");
    }

    @Test
    @DisplayName("DYN-05 (US-644) — l'adresse d'expédition des courriels d'invitation est facultative, celle de la "
            + "plateforme à défaut, par paramètre du module « usager »")
    void expediteurDesInvitations() {
        ChampDeConfiguration expediteur = champ(modules.moduleUsager(), "expediteurDesInvitations");

        assertThat(expediteur.obligatoire()).isFalse();
        assertThat(expediteur.defaut()).isNull();
    }
}
