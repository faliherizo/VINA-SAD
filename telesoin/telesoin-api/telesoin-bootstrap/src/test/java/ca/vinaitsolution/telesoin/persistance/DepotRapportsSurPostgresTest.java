package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.alerte.TraiterAlerte;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.application.parc.GererLeParc;
import ca.vinaitsolution.telesoin.application.protocole.InscrireUsagerAuSuivi;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegleAlerteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.Repositories;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.DepotRapports;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Rapports produits en base, sur le jeu de démonstration de la Capitale-Nationale.
 *
 * <p>Les agrégations sont faites par PostgreSQL, puis repliées par l'adaptateur. Ce qui est
 * éprouvé : chaque type se produit sur des données réelles, chaque ligne a le nombre de colonnes
 * déclaré (invariante du domaine), et les causes de non-adhésion sont rangées dans la bonne colonne.
 */
@DisplayName("Rapports sur PostgreSQL")
class DepotRapportsSurPostgresTest extends SurPostgresReel {

    /** Colonnes du rapport d'adhésion : protocole, total, satisfaites, non prises, non transmises, %. */
    private static final int ADHESION_NON_TRANSMISES = 4;
    private static final int ADHESION_POURCENTAGE = 5;

    @Autowired
    private DepotRapports depot;

    private static ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("gestionnaire", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_PILOTAGE));
    }

    private static PortefeuilleRapport derniersSoixanteJours() {
        return PortefeuilleRapport.derniersJours(60, Instant.now().plus(Duration.ofDays(1)));
    }

    private Rapport capitaleNationale(TypeRapport type) {
        return depot.produire(contexte(IdentifiantEtablissement.capitaleNationale()), type,
                derniersSoixanteJours());
    }

    @ParameterizedTest
    @EnumSource(TypeRapport.class)
    @DisplayName("chaque type de rapport se produit sur le jeu de démonstration")
    void chaqueTypeSeProduit(TypeRapport type) {
        Rapport rapport = capitaleNationale(type);

        assertThat(rapport.type()).isEqualTo(type);
        assertThat(rapport.lignes()).allSatisfy(ligne ->
                assertThat(ligne).hasSize(type.colonnes().size()));
    }

    @Test
    @DisplayName("une mesure prise mais non transmise est comptée dans sa propre colonne")
    void priseNonTransmise() {
        // Dans le jeu de démonstration, l'occurrence prise mais non transmise est en Abitibi.
        List<List<String>> lignes = depot.produire(
                contexte(IdentifiantEtablissement.abitibiTemiscamingue()), TypeRapport.ADHESION,
                derniersSoixanteJours()).lignes();

        assertThat(lignes).isNotEmpty();
        assertThat(lignes.stream().mapToLong(l -> Long.parseLong(l.get(ADHESION_NON_TRANSMISES))).sum())
                .isPositive();
        assertThat(lignes).allSatisfy(ligne ->
                assertThat(ligne.get(ADHESION_POURCENTAGE)).matches("\\d{1,3}\\.\\d"));
    }

    @Test
    @DisplayName("les délais médians de prise en charge sont des minutes entières non négatives")
    void delaisMedians() {
        List<List<String>> lignes = capitaleNationale(TypeRapport.ALERTES).lignes();

        assertThat(lignes).isNotEmpty();
        assertThat(lignes).allSatisfy(ligne -> assertThat(Long.parseLong(ligne.get(3)))
                .isNotNegative());
    }

    @Test
    @DisplayName("un établissement sans activité produit des rapports vides, pas des erreurs")
    void etablissementSansActivite() {
        ContexteAutorisation vide = contexte(nouvelEtablissement());

        for (TypeRapport type : TypeRapport.values()) {
            assertThat(depot.produire(vide, type, derniersSoixanteJours()).lignes())
                    .as(type.name()).isEmpty();
        }
    }

    @Autowired private InscrireUsagerAuSuivi inscrire;
    @Autowired private EnregistrerMesureRecue mesures;
    @Autowired private ConsulterFileAlertes file;
    @Autowired private TraiterAlerte traiter;
    @Autowired private DocumenterUneIntervention documenter;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private GererLeParc parc;
    @Autowired private Repositories.RegleAlerteRepository regles;

    /** Inscrit un usager sous un protocole à règle hors seuil, puis provoque une alerte urgente. */
    private String usagerAvecAlerte(ContexteAutorisation contexte, String protocole) {
        IdentifiantUsager usager = inscritAuRegistre(contexte.etablissement());
        inscrire.executer(contexte, new InscrireUsagerAuSuivi.Commande(usager, protocole, 1, null,
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)),
                Map.of(Parametre.SATURATION_OXYGENE, Duration.ofHours(6)), Duration.ofHours(1)));
        mesures.executer(new EnregistrerMesureRecue.Commande(usager, Parametre.SATURATION_OXYGENE,
                new BigDecimal("86"), Instant.now(), "OXY-" + usager.valeur(), ModeCollecte.AUTOMATIQUE));
        UUID appel = UUID.fromString(referentiels.options(contexte, NoteIntervention.REFERENTIEL_DU_TYPE, null, "fr")
                .stream().filter(valeur -> valeur.code().equals("APPEL_TELEPHONIQUE")).findFirst().orElseThrow().id());
        documenter.consigner(contexte, new DocumenterUneIntervention.CommandeNote(usager,
                appel, "Appel de suivi", 15, null, Instant.now()));
        return file.parUsager(contexte, usager, 1).getFirst().identifiant();
    }

    @Test
    @DisplayName("activité, délais médians de prise en charge et parc se calculent sur des données réelles")
    void scenarioComplet() {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        ContexteAutorisation contexte = new ContexteAutorisation("inf.essai", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PARC,
                        Role.ROLE_TS_PILOTAGE));
        String protocole = "RAPPORT-" + UUID.randomUUID();
        RegleAlerteJpa regle = new RegleAlerteJpa();
        regle.setCodeProtocole(protocole);
        regle.setVersionProtocole(1);
        regle.setCode("SPO2-BAS");
        regle.setTypeRegle(RegleAlerteJpa.TypeRegle.HORS_SEUIL);
        regle.setParametre(Parametre.SATURATION_OXYGENE);
        regle.setNiveau(NiveauAlerte.URGENTE);
        regles.save(regle);
        List<String> alertes = List.of(usagerAvecAlerte(contexte, protocole),
                usagerAvecAlerte(contexte, protocole), usagerAvecAlerte(contexte, protocole));
        parc.entrerEnParc(contexte, new GererLeParc.CommandeEntree("SN-" + UUID.randomUUID(),
                FamilleAppareil.OXYMETRE, "Modèle d'essai"));

        // Deux prises en charge : médiane d'un nombre pair de délais.
        traiter.prendreEnCharge(contexte, UUID.fromString(alertes.get(0)));
        traiter.prendreEnCharge(contexte, UUID.fromString(alertes.get(1)));
        List<String> urgentesPaires = depot.produire(contexte, TypeRapport.ALERTES,
                derniersSoixanteJours()).lignes().getFirst();
        // Trois : médiane d'un nombre impair.
        traiter.prendreEnCharge(contexte, UUID.fromString(alertes.get(2)));
        List<String> urgentesImpaires = depot.produire(contexte, TypeRapport.ALERTES,
                derniersSoixanteJours()).lignes().getFirst();

        assertThat(urgentesPaires.getFirst()).isEqualTo(NiveauAlerte.URGENTE.name());
        assertThat(Long.parseLong(urgentesPaires.get(3))).isNotNegative();
        assertThat(Long.parseLong(urgentesImpaires.get(3))).isNotNegative();
        assertThat(urgentesImpaires.get(1)).isEqualTo("3");

        List<String> activite = depot.produire(contexte, TypeRapport.ACTIVITE_CLINIQUE,
                derniersSoixanteJours()).lignes().getFirst();
        // Équipe (aucune : « SANS_EQUIPE »), type, nombre de notes, minutes, usagers distincts.
        assertThat(activite).containsExactly("SANS_EQUIPE",
                "APPEL_TELEPHONIQUE", "3", "45", "3");

        List<String> appareils = depot.produire(contexte, TypeRapport.PARC,
                derniersSoixanteJours()).lignes().getFirst();
        assertThat(appareils.getFirst()).isEqualTo(FamilleAppareil.OXYMETRE.name());
        assertThat(appareils.get(2)).isEqualTo("1");
    }
}
