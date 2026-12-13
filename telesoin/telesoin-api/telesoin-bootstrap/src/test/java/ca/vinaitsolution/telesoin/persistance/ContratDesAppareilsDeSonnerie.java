package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.AppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-634 (ADR-0251) — contrat du dépôt des appareils de sonnerie, joué sur chaque SGBD : un appareil se relit à
 * l'identique par son dossier; le même jeton réinscrit passe à la nouvelle personne sans doublon; un jeton de 4 096
 * caractères tient (la clé est son empreinte); le retrait d'une personne ne touche pas l'appareil d'une autre; rien ne
 * franchit l'établissement.
 */
public interface ContratDesAppareilsDeSonnerie extends BaseDuContratJpa {

    Instant INSCRIPTION = Instant.parse("2027-11-15T12:00:00.123456Z");

    DepotAppareilsDeSonnerie depotDesAppareils();

    private DepotAppareilsDeSonnerie appareils() {
        return sousLaPortee(DepotAppareilsDeSonnerie.class, depotDesAppareils());
    }

    private static JetonDeSonnerie fcm(String marque) {
        return new JetonDeSonnerie(VoieDeSonnerie.FCM, marque + ":" + UUID.randomUUID().toString().replace("-", "_"));
    }

    @Test
    @DisplayName("un appareil se relit par son dossier, à l'identique; un autre dossier ne le voit pas")
    default void seRelitParSonDossier() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        AppareilDeSonnerie iphone = new AppareilDeSonnerie(ici, usager.toString(), usager,
                new JetonDeSonnerie(VoieDeSonnerie.APNS_VOIP, UUID.randomUUID().toString().replace("-", "").repeat(2)),
                INSCRIPTION);
        AppareilDeSonnerie android = new AppareilDeSonnerie(ici, "proche.lavoie", usager, fcm("android"),
                INSCRIPTION.plusSeconds(1));

        appareils().enregistrer(iphone);
        appareils().enregistrer(android);

        assertThat(appareils().duDossier(ici, usager)).containsExactly(iphone, android);
        assertThat(appareils().duDossier(ici, new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("le même jeton réinscrit passe à la nouvelle personne et au nouveau dossier, sans doublon")
    default void unJetonReinscritChangeDeTitulaire() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager premier = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantUsager second = new IdentifiantUsager(UUID.randomUUID());
        JetonDeSonnerie jeton = fcm("prete");

        appareils().enregistrer(new AppareilDeSonnerie(ici, "proche.a", premier, jeton, INSCRIPTION));
        AppareilDeSonnerie repris = new AppareilDeSonnerie(ici, "proche.b", second, jeton,
                INSCRIPTION.plus(1, ChronoUnit.DAYS));
        appareils().enregistrer(repris);

        assertThat(appareils().duDossier(ici, premier)).isEmpty();
        assertThat(appareils().duDossier(ici, second)).containsExactly(repris);
    }

    @Test
    @DisplayName("un jeton de 4 096 caractères tient : la clé est son empreinte")
    default void unJetonLongTient() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        AppareilDeSonnerie long4096 = new AppareilDeSonnerie(ici, usager.toString(), usager,
                new JetonDeSonnerie(VoieDeSonnerie.FCM, "L".repeat(4096)), INSCRIPTION);

        appareils().enregistrer(long4096);

        assertThat(appareils().duDossier(ici, usager)).containsExactly(long4096);
    }

    @Test
    @DisplayName("retirer un jeton périmé l'efface; le retrait d'une personne ne touche que son appareil")
    default void retraits() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        AppareilDeSonnerie celuiDeLUsager = new AppareilDeSonnerie(ici, usager.toString(), usager, fcm("usager"),
                INSCRIPTION);
        AppareilDeSonnerie celuiDuProche = new AppareilDeSonnerie(ici, "proche.lavoie", usager, fcm("proche"),
                INSCRIPTION);
        appareils().enregistrer(celuiDeLUsager);
        appareils().enregistrer(celuiDuProche);

        appareils().retirerDe(ici, "proche.lavoie", celuiDeLUsager.jeton().valeur());
        appareils().retirerDe(ici, "proche.lavoie", "jamais:inscrit" + "x".repeat(30));
        assertThat(appareils().duDossier(ici, usager)).hasSize(2);

        appareils().retirerDe(ici, "proche.lavoie", celuiDuProche.jeton().valeur());
        appareils().retirer(ici, celuiDeLUsager.jeton());
        assertThat(appareils().duDossier(ici, usager)).isEmpty();
    }

    @Test
    @DisplayName("un autre établissement ne lit pas les appareils de celui-ci")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        appareils().enregistrer(new AppareilDeSonnerie(ici, usager.toString(), usager, fcm("ici"), INSCRIPTION));

        assertThat(sous(ailleurs, () -> depotDesAppareils().duDossier(ici, usager))).isEmpty();
        assertThat(appareils().duDossier(ailleurs, usager)).isEmpty();
    }
}
