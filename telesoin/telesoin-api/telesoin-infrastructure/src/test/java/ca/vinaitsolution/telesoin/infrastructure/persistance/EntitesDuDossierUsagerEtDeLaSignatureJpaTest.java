package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.signature.Etape;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Identifiants et clés composites des entités du lot h-3 (US-609-h3, ADR-0229) : l'identifiant que Spring Data voit
 * est celui de la clé primaire; Hibernate range et retrouve une ligne par sa clé composite, qui doit valoir par ses
 * seules composantes. Les actes d'avant les circuits, sans ordre, se rangent par leur étape. La relecture et les
 * factories, elles, sont éprouvées par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA du dossier usager et de la signature : identifiant, clés composites, ordre des actes")
class EntitesDuDossierUsagerEtDeLaSignatureJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();

    private static <T> T avec(T ligne, String nom, Object valeur) throws ReflectiveOperationException {
        for (Class<?> classe = ligne.getClass(); classe != null; classe = classe.getSuperclass()) {
            try {
                Field champ = classe.getDeclaredField(nom);
                champ.setAccessible(true);
                champ.set(ligne, valeur);
                return ligne;
            } catch (NoSuchFieldException ailleurs) {
                // Le champ est déclaré plus haut dans la hiérarchie de l'entité.
            }
        }
        throw new NoSuchFieldException(nom);
    }

    @Test
    @DisplayName("chaque entité à identifiant simple rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        assertThat(avec(new ConsigneDeSecuriteJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new MilieuDeVieJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ImportDeDemarrageJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DeclarationDeConsentementJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ActeDeSignatureJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new AttestationDeSignatureHorsLigneJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new FicheUsagerJpa(), "usagerId", UN).getId()).isEqualTo(UN);
        assertThat(avec(new SignaturePersonnelleJpa(), "enveloppe", "env-12345678").getId()).isEqualTo("env-12345678");
    }

    @Test
    @DisplayName("les lignes rangées d'une fiche rendent leur usager et leur rang comme clé")
    void lignesRangeesDUneFiche() throws ReflectiveOperationException {
        assertThat(avec(avec(new AdresseDeLaFicheJpa(), "usagerId", UN), "rang", 2).getId())
                .isEqualTo(new RangDansLaFiche(UN, 2));
        assertThat(avec(avec(new IdentifiantSourceDeLaFicheJpa(), "usagerId", UN), "rang", 1).getId())
                .isEqualTo(new RangDansLaFiche(UN, 1));
        assertThat(avec(avec(new PersonneRessourceDeLaFicheJpa(), "usagerId", UN), "rang", 3).getId())
                .isEqualTo(new RangDansLaFiche(UN, 3));
    }

    @Test
    @DisplayName("le rang dans une fiche vaut par son usager et son rang")
    void rangDansLaFiche() {
        RangDansLaFiche rang = new RangDansLaFiche(UN, 1);

        assertThat(rang).isEqualTo(new RangDansLaFiche(UN, 1)).hasSameHashCodeAs(new RangDansLaFiche(UN, 1))
                .isNotEqualTo(new RangDansLaFiche(DEUX, 1)).isNotEqualTo(new RangDansLaFiche(UN, 2))
                .isNotEqualTo(new RangDansLaFiche()).isNotEqualTo(UN);
    }

    @Test
    @DisplayName("le rang dans un circuit vaut par sa règle ou son document et son rang")
    void rangDansLeCircuit() throws ReflectiveOperationException {
        RangDansLeCircuit rang = new RangDansLeCircuit(UN, 1);

        assertThat(rang).isEqualTo(new RangDansLeCircuit(UN, 1)).hasSameHashCodeAs(new RangDansLeCircuit(UN, 1))
                .isNotEqualTo(new RangDansLeCircuit(DEUX, 1)).isNotEqualTo(new RangDansLeCircuit(UN, 2))
                .isNotEqualTo(new RangDansLeCircuit()).isNotEqualTo(UN);
        assertThat(avec(avec(new EtapeDeRegleDeSignatureJpa(), "porteur", UN), "rang", 1).getId()).isEqualTo(rang);
    }

    @Test
    @DisplayName("la clé d'un changement de fiche vaut par sa version et son champ")
    void cleDUnChangement() throws ReflectiveOperationException {
        ChangementDeLaFicheJpa.Cle cle = new ChangementDeLaFicheJpa.Cle(UN, "adresses");

        assertThat(cle).isEqualTo(new ChangementDeLaFicheJpa.Cle(UN, "adresses"))
                .hasSameHashCodeAs(new ChangementDeLaFicheJpa.Cle(UN, "adresses"))
                .isNotEqualTo(new ChangementDeLaFicheJpa.Cle(DEUX, "adresses"))
                .isNotEqualTo(new ChangementDeLaFicheJpa.Cle(UN, "langue"))
                .isNotEqualTo(new ChangementDeLaFicheJpa.Cle()).isNotEqualTo("adresses");
        assertThat(avec(avec(new ChangementDeLaFicheJpa(), "versionId", UN), "champ", "adresses").getId())
                .isEqualTo(cle);
    }

    @Test
    @DisplayName("la clé d'une ligne d'import vaut par son import et son numéro")
    void cleDUneLigneDImport() throws ReflectiveOperationException {
        LigneDImportDeDemarrageJpa.Cle cle = new LigneDImportDeDemarrageJpa.Cle(UN, 1);

        assertThat(cle).isEqualTo(new LigneDImportDeDemarrageJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new LigneDImportDeDemarrageJpa.Cle(UN, 1))
                .isNotEqualTo(new LigneDImportDeDemarrageJpa.Cle(DEUX, 1))
                .isNotEqualTo(new LigneDImportDeDemarrageJpa.Cle(UN, 2))
                .isNotEqualTo(new LigneDImportDeDemarrageJpa.Cle()).isNotEqualTo(UN);
        assertThat(avec(avec(new LigneDImportDeDemarrageJpa(), "importId", UN), "numero", 1).getId()).isEqualTo(cle);
    }

    @Test
    @DisplayName("la clé d'un événement reçu vaut par son fournisseur et son identifiant chez lui")
    void cleDUnEvenementRecu() throws ReflectiveOperationException {
        EvenementDeSignatureRecuJpa.Cle cle = new EvenementDeSignatureRecuJpa.Cle("vinasign", "evt-12345678");

        assertThat(cle).isEqualTo(new EvenementDeSignatureRecuJpa.Cle("vinasign", "evt-12345678"))
                .hasSameHashCodeAs(new EvenementDeSignatureRecuJpa.Cle("vinasign", "evt-12345678"))
                .isNotEqualTo(new EvenementDeSignatureRecuJpa.Cle("autre", "evt-12345678"))
                .isNotEqualTo(new EvenementDeSignatureRecuJpa.Cle("vinasign", "evt-87654321"))
                .isNotEqualTo(new EvenementDeSignatureRecuJpa.Cle()).isNotEqualTo("vinasign");
        assertThat(avec(avec(new EvenementDeSignatureRecuJpa(), "fournisseur", "vinasign"), "identifiant",
                "evt-12345678").getId()).isEqualTo(cle);
    }

    private static ActeDeSignatureJpa acte(Integer ordre, Etape etape, Instant le)
            throws ReflectiveOperationException {
        return avec(avec(avec(new ActeDeSignatureJpa(), "ordre", ordre), "etape", etape), "survenuLe", le);
    }

    @Test
    @DisplayName("les actes d'avant les circuits, sans ordre, se rangent par étape puis par instant")
    void ordreDesActesSansCircuit() throws ReflectiveOperationException {
        Instant le = Instant.parse("2026-12-01T14:00:00Z");
        ActeDeSignatureJpa approbation = acte(null, Etape.APPROBATION, le);
        ActeDeSignatureJpa signature = acte(null, Etape.SIGNATURE, le.plusSeconds(60));
        ActeDeSignatureJpa premiereCosignature = acte(null, Etape.COSIGNATURE, le);
        ActeDeSignatureJpa secondeCosignature = acte(null, Etape.COSIGNATURE, le.plusSeconds(30));

        assertThat(List.of(approbation, secondeCosignature, signature, premiereCosignature).stream()
                .sorted(ActeDeSignatureJpa.DANS_LE_DOSSIER).toList())
                .containsExactly(signature, premiereCosignature, secondeCosignature, approbation);
    }
}
