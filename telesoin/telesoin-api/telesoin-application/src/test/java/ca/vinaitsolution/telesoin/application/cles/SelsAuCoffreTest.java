package ca.vinaitsolution.telesoin.application.cles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SelsEnveloppesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.application.evaluation.ContratDesSelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme;
import ca.vinaitsolution.telesoin.domain.evaluation.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.evaluation.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le sel de pseudonymisation au coffre (Devis 16.10; ADR-0060, ADR-0101) : un sel par établissement, enveloppé par sa
 * clé maîtresse, versionné, chaque étape au registre des clés; sur le double en mémoire du service de clés.
 */
@DisplayName("Sel de pseudonymisation au coffre (ADR-0101)")
class SelsAuCoffreTest extends ContratDesSelsDePseudonymisation {

    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitation", ICI, Set.of(),
            Set.of(Role.ROLE_TS_SUPER_ADMIN));

    private final ServiceDeClesEnMemoire service = new ServiceDeClesEnMemoire();
    private final RegistreDesClesEnMemoire registre = new RegistreDesClesEnMemoire();
    private final SelsEnveloppesEnMemoire depot = new SelsEnveloppesEnMemoire();
    private final GererLesCles cles = new GererLesCles(service, registre, Clock.fixed(MAINTENANT, ZoneOffset.UTC),
            UUID::randomUUID);
    private final SelsAuCoffre sels = new SelsAuCoffre(new SelsAuCoffre.Dependances(service, depot, cles,
            new SecureRandom()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    @Override
    protected SelsDePseudonymisation sels() {
        return sels;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-SEL" + COMPTEUR.incrementAndGet());
    }

    private List<NatureDEvenementDeCle> natures(IdentifiantEtablissement etablissement) {
        return registre.historique(etablissement).stream().map(EvenementDeCle::nature).toList();
    }

    @Test
    @DisplayName("au premier besoin : clé générée, sel version 1 enveloppé — jamais en clair — et consigné")
    void generation() {
        SelDePseudonymisation sel = sels.courant(ICI);

        assertThat(sel.version()).isOne();
        assertThat(sel.valeur()).hasSize(64);
        SelEnveloppe enveloppe = depot.versions(ICI).getFirst();
        assertThat(HexFormat.of().formatHex(enveloppe.sel().octets())).isNotEqualTo(sel.valeur());
        assertThat(enveloppe.par()).isEqualTo("systeme");
        assertThat(natures(ICI)).containsExactly(NatureDEvenementDeCle.GENEREE, NatureDEvenementDeCle.SEL_GENERE);
        assertThat(registre.historique(ICI).getLast().versionDeCle()).isEqualTo("sel-v1");
    }

    @Test
    @DisplayName("un sel par établissement : le même usager n'a pas le même pseudonyme ailleurs")
    void parEtablissement() {
        IdentifiantEtablissement ailleurs = IdentifiantEtablissement.abitibiTemiscamingue();

        assertThat(Pseudonyme.sous(USAGER, sels.courant(ICI)))
                .isNotEqualTo(Pseudonyme.sous(USAGER, sels.courant(ailleurs)));
    }

    @Test
    @DisplayName("la clé déjà générée par un chiffrement n'est pas consignée deux fois")
    void cleDejaGeneree() {
        new ChiffrerAuRepos(service, cles, new SecureRandom()).chiffrer(ICI, new byte[] {1, 2, 3});

        sels.courant(ICI);

        assertThat(natures(ICI)).containsExactly(NatureDEvenementDeCle.GENEREE, NatureDEvenementDeCle.SEL_GENERE);
    }

    @Test
    @DisplayName("renouvelé, le sel passe en version 2; la version 1 reste au registre et les anciens pseudonymes aussi")
    void renouvellement() {
        SelDePseudonymisation premier = sels.courant(ICI);
        Pseudonyme remis = Pseudonyme.sous(USAGER, premier);

        GererLesCles.VueEvenement evenement = sels.renouveler(EXPLOITATION, ICI, "  Fin de la phase 1 de l'évaluation ");

        SelDePseudonymisation second = sels.courant(ICI);
        assertThat(second.version()).isEqualTo(2);
        assertThat(Pseudonyme.sous(USAGER, second)).isNotEqualTo(remis);
        assertThat(Pseudonyme.sous(USAGER, premier)).as("l'ancienne version recalcule les pseudonymes remis")
                .isEqualTo(remis);
        assertThat(depot.versions(ICI)).extracting(SelEnveloppe::version).containsExactly(1, 2);
        assertThat(evenement.nature()).isEqualTo("SEL_RENOUVELE");
        assertThat(evenement.versionDeCle()).isEqualTo("sel-v2");
        assertThat(evenement.par()).isEqualTo("exploitation");
        assertThat(evenement.motif()).isEqualTo("Fin de la phase 1 de l'évaluation");
    }

    @Test
    @DisplayName("renouveler : réservé à l'exploitation, motivé, et seulement un sel déjà généré")
    void renouvellementRefuse() {
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));

        assertThatThrownBy(() -> sels.renouveler(pilote, ICI, "Motif")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> sels.renouveler(EXPLOITATION, ICI, "Motif"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rien à renouveler");
        sels.courant(ICI);
        assertThatThrownBy(() -> sels.renouveler(EXPLOITATION, ICI, " ")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("motif");
        assertThatThrownBy(() -> sels.renouveler(EXPLOITATION, ICI, null)).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("la clé détruite à la fin du contrat : le sel est illisible et aucun ne se crée")
    void effacementCryptographique() {
        sels.courant(ICI);
        cles.effacer(ICI, "exploitation");

        assertThatThrownBy(() -> sels.courant(ICI)).isInstanceOf(CleDetruite.class);
        IdentifiantEtablissement neuf = nouvelEtablissement();
        sels.courant(neuf);
        cles.effacer(neuf, "exploitation");
        assertThatThrownBy(() -> sels.renouveler(EXPLOITATION, neuf, "Après destruction"))
                .isInstanceOf(CleDetruite.class);
    }

    @Test
    @DisplayName("deux créations concurrentes : la première fait foi; un renouvellement doublé est refusé en clair")
    void concurrence() {
        SelsEnveloppesEnMemoire deja = new SelsEnveloppesEnMemoire() {
            @Override
            public synchronized boolean ajouterSiAbsente(SelEnveloppe sel) {
                // L'enveloppe d'une autre instance, arrivée la première, occupe déjà la version.
                super.ajouterSiAbsente(sel);
                return false;
            }
        };
        SelsAuCoffre concurrents = new SelsAuCoffre(new SelsAuCoffre.Dependances(service, deja, cles,
                new SecureRandom()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));

        assertThat(concurrents.courant(ICI).version()).isOne();
        assertThat(natures(ICI)).doesNotContain(NatureDEvenementDeCle.SEL_GENERE);
        assertThatThrownBy(() -> concurrents.renouveler(EXPLOITATION, ICI, "Doublé"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("renouvelé par ailleurs");
    }
}
