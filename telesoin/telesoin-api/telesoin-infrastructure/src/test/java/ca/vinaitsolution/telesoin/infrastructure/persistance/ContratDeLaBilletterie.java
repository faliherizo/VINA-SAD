package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.EtatDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.OccurrenceDIncident;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link Billetterie} et {@link SuiviDesBillets} (ADR-0105), exécuté contre chaque réalisation — le
 * double en mémoire et la billetterie JPA sur PostgreSQL et SQL Server (ADR-0258) : même comportement observable,
 * refus compris.
 *
 * <p>Chaque essai travaille sur son établissement, ses empreintes et une année tirée au hasard dans un siècle lointain :
 * la base réelle est partagée par d'autres essais.
 */
public abstract class ContratDeLaBilletterie {

    protected abstract Billetterie billetterie();

    protected abstract SuiviDesBillets suivi();

    /** Un établissement inscrit, propre à l'essai. */
    protected abstract IdentifiantEtablissement etablissement();

    /**
     * Ce traitement, mené sur un autre fil que celui de l'essai pour cet établissement : sur une vraie base, sous sa
     * portée, comme le cas d'utilisation qui l'appelle en service.
     */
    protected <T> T dans(IdentifiantEtablissement etablissement, Supplier<T> traitement) {
        return traitement.get();
    }

    private final int annee = ThreadLocalRandom.current().nextInt(2200, 9999);
    private final Instant h0 = Instant.parse("2200-01-01T00:00:00Z")
            .plus(ThreadLocalRandom.current().nextLong(0, 500_000), ChronoUnit.HOURS);

    private Geste geste(String par, long minutes) {
        return new Geste(UUID.randomUUID(), par, h0.plusSeconds(minutes * 60));
    }

    private BilletDeSoutien ouvrir(IdentifiantEtablissement etablissement, long minutes) {
        BilletDeSoutien billet = BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(),
                billetterie().reserverUnNumero(annee), geste("louise", minutes)), etablissement,
                new SaisieDeLaDemande(CategorieDeDemande.ANOMALIE, "Agenda vide", "Rien ne s'affiche.",
                        PrioriteDeSoutien.P3));
        billetterie().ouvrir(billet);
        return billet;
    }

    private BilletDeSoutien ouvrirPourLAlerte(EmpreinteDAlerte empreinte, long minutes) {
        BilletDeSoutien billet = BilletDeSoutien.ouvrirPourUnIncident(new Ouverture(UUID.randomUUID(),
                billetterie().reserverUnNumero(annee), geste(BilletDeSoutien.SUPERVISION, minutes)),
                new OccurrenceDIncident(empreinte, h0.plusSeconds(minutes * 60), "TelesoinInstanceInjoignable",
                        "Une instance ne répond plus."), PrioriteDeSoutien.P1, UUID.randomUUID());
        billetterie().ouvrir(billet);
        return billet;
    }

    private static EmpreinteDAlerte empreinte() {
        return new EmpreinteDAlerte(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
    }

    @Test
    @DisplayName("les numéros d'une année se suivent depuis 1, propres à chaque année")
    void numeros() {
        assertThat(billetterie().reserverUnNumero(annee)).isEqualTo(NumeroDeReference.de(annee, 1));
        assertThat(billetterie().reserverUnNumero(annee)).isEqualTo(NumeroDeReference.de(annee, 2));
        int autre = annee == 9998 ? 2200 : annee + 1;
        assertThat(billetterie().reserverUnNumero(autre).annee()).isEqualTo(autre);
    }

    @Test
    @DisplayName("des réservations simultanées n'obtiennent jamais le même numéro")
    void numerosSimultanes() throws Exception {
        List<Callable<NumeroDeReference>> reservations = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            reservations.add(() -> billetterie().reserverUnNumero(annee));
        }
        Set<NumeroDeReference> obtenus = new HashSet<>();
        try (ExecutorService executeur = Executors.newFixedThreadPool(4)) {
            for (Future<NumeroDeReference> numero : executeur.invokeAll(reservations)) {
                obtenus.add(numero.get());
            }
        }
        assertThat(obtenus).hasSize(20);
    }

    @Test
    @DisplayName("des ouvertures simultanées dans un même établissement prennent des numéros distincts, sans trou")
    void ouverturesSimultanees() throws Exception {
        IdentifiantEtablissement ici = etablissement();
        int nombre = 16;
        List<Callable<BilletDeSoutien>> ouvertures = new ArrayList<>();
        for (int rang = 0; rang < nombre; rang++) {
            long minutes = rang;
            ouvertures.add(() -> dans(ici, () -> ouvrir(ici, minutes)));
        }
        try (ExecutorService executeur = Executors.newFixedThreadPool(4)) {
            for (Future<BilletDeSoutien> ouverture : executeur.invokeAll(ouvertures)) {
                ouverture.get();
            }
        }

        assertThat(suivi().de(ici)).extracting(BilletDeSoutien::numero)
                .containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, nombre)
                        .mapToObj(rang -> NumeroDeReference.de(annee, rang)).toList());
    }

    @Test
    @DisplayName("une demande ouverte se relit avec son historique; un fait ajouté s'y retrouve en dernier, une fois")
    void ouvrirPuisConsigner() {
        BilletDeSoutien billet = ouvrir(etablissement(), 0);
        BilletDeSoutien qualifie = billet.qualifier(geste("soutien.a", 5), PrioriteDeSoutien.P2);
        billetterie().consigner(qualifie);
        billetterie().consigner(qualifie.prendreEnCharge(geste("soutien.a", 10)));
        BilletDeSoutien relu = billetterie().billet(billet.identifiant()).orElseThrow();
        BilletDeSoutien commente = relu.commenter(geste("soutien.a", 20), "Note interne.", true);
        billetterie().consigner(commente);
        billetterie().consigner(commente);

        BilletDeSoutien relue = billetterie().billet(billet.identifiant()).orElseThrow();
        assertThat(relue.evenements()).isEqualTo(commente.evenements());
        assertThat(relue.numero()).isEqualTo(billet.numero());
        assertThat(relue.etablissement()).contains(etablissement());
        assertThat(relue.saisie()).isEqualTo(billet.saisie());
        assertThat(relue.priorite()).contains(PrioriteDeSoutien.P2);
        assertThat(relue.dernier().interne()).isTrue();
        assertThat(billetterie().billet(UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("un geste fait sur un état périmé est refusé; une demande ou un numéro déjà consigné aussi")
    void refus() {
        BilletDeSoutien billet = ouvrir(etablissement(), 0);
        billetterie().consigner(billet.prendreEnCharge(geste("soutien.a", 1)));
        BilletDeSoutien perime = billet.commenter(geste("louise", 2), "Sur un état périmé.", false);
        assertThatThrownBy(() -> billetterie().consigner(perime)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> billetterie().ouvrir(billet)).isInstanceOf(RegleMetierViolee.class);
        BilletDeSoutien memeNumero = BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(), billet.numero(),
                geste("louise", 3)), etablissement(), billet.saisie());
        assertThatThrownBy(() -> billetterie().ouvrir(memeNumero)).isInstanceOf(RegleMetierViolee.class);
        assertThat(billetterie().billet(memeNumero.identifiant())).isEmpty();
        assertThat(billetterie().billet(billet.identifiant()).orElseThrow().etat())
                .isEqualTo(EtatDuBillet.PRIS_EN_CHARGE);
    }

    @Test
    @DisplayName("les listes : par établissement, non fermées, ouvertes pendant une période; de la plus récente à la "
            + "plus ancienne")
    void listes() {
        BilletDeSoutien ancienne = ouvrir(etablissement(), 0);
        BilletDeSoutien recente = ouvrir(etablissement(), 60);
        BilletDeSoutien fermee = ouvrir(etablissement(), 30);
        BilletDeSoutien resolue = fermee.prendreEnCharge(geste("s", 31));
        billetterie().consigner(resolue);
        resolue = resolue.resoudre(geste("s", 32), "Fait.");
        billetterie().consigner(resolue);
        billetterie().consigner(resolue.fermer(geste("s", 33)));
        BilletDeSoutien supervision = ouvrirPourLAlerte(empreinte(), 45);

        assertThat(suivi().de(etablissement())).extracting(BilletDeSoutien::identifiant)
                .containsExactly(recente.identifiant(), fermee.identifiant(), ancienne.identifiant());
        List<UUID> nonFermees = suivi().nonFermees().stream().map(BilletDeSoutien::identifiant).toList();
        assertThat(nonFermees).contains(recente.identifiant(), ancienne.identifiant(), supervision.identifiant())
                .doesNotContain(fermee.identifiant());
        assertThat(suivi().ouvertesPendant(new FenetreTemporelle(h0.plusSeconds(30 * 60), h0.plusSeconds(45 * 60))))
                .extracting(BilletDeSoutien::identifiant)
                .containsExactly(supervision.identifiant(), fermee.identifiant());
    }

    @Test
    @DisplayName("une demande fermée puis rouverte redevient non fermée")
    void rouverte() {
        BilletDeSoutien billet = ouvrir(etablissement(), 0).prendreEnCharge(geste("s", 1));
        billetterie().consigner(billet);
        billet = billet.resoudre(geste("s", 2), "Fait.");
        billetterie().consigner(billet);
        billet = billet.fermer(geste("louise", 3));
        billetterie().consigner(billet);
        billet = billet.rouvrir(geste("louise", 4), "Revenu.", java.util.Optional.of(java.time.Duration.ofDays(1)));
        billetterie().consigner(billet);
        UUID identifiant = billet.identifiant();
        assertThat(suivi().nonFermees()).extracting(BilletDeSoutien::identifiant).contains(identifiant);
    }

    @Test
    @DisplayName("une demande de la supervision : sans établissement, retrouvée par son alerte, avec son occurrence")
    void supervision() {
        EmpreinteDAlerte empreinte = empreinte();
        BilletDeSoutien premiere = ouvrirPourLAlerte(empreinte, 0);
        BilletDeSoutien seconde = ouvrirPourLAlerte(empreinte, 90);
        ouvrirPourLAlerte(empreinte(), 10);
        billetterie().consigner(premiere.noterLeRetablissement(geste(BilletDeSoutien.SUPERVISION, 30)));

        List<BilletDeSoutien> pourLAlerte = billetterie().ouvertesPourLAlerte(empreinte);
        assertThat(pourLAlerte).extracting(BilletDeSoutien::identifiant)
                .containsExactly(seconde.identifiant(), premiere.identifiant());
        BilletDeSoutien relue = pourLAlerte.getLast();
        assertThat(relue.etablissement()).isEmpty();
        assertThat(relue.incident()).isEqualTo(premiere.incident());
        assertThat(relue.priorite()).contains(PrioriteDeSoutien.P1);
        assertThat(relue.incidentRetabliA()).contains(h0.plusSeconds(30 * 60));
        assertThat(suivi().de(etablissement())).isEmpty();
    }
}
