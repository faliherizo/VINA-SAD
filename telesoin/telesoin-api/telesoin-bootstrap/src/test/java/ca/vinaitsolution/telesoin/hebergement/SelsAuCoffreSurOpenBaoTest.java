package ca.vinaitsolution.telesoin.hebergement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cles.GererLesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.doubles.RegistreDesClesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SelsEnveloppesEnMemoire;
import ca.vinaitsolution.telesoin.application.evaluation.ContratDesSelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Le sel de pseudonymisation au coffre (ADR-0101) sur un coffre OpenBao réel (ADR-0161) : même contrat que sur le bac
 * à sable Lowkey Vault et le repli de développement. Le sel est enveloppé par la clé de l'établissement au moteur
 * transit; une rotation ne le perd pas, la destruction de la clé le rend illisible.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Sel de pseudonymisation au coffre, sur OpenBao — contrat du port (ADR-0101, ADR-0161)")
class SelsAuCoffreSurOpenBaoTest extends ContratDesSelsDePseudonymisation {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private CoffreDeClesOpenBaoDEssai coffre;
    private ServiceDeCles service;
    private GererLesCles cles;
    private SelsAuCoffre sels;

    @BeforeAll
    void demarrer() throws Exception {
        coffre = new CoffreDeClesOpenBaoDEssai();
        service = coffre.service();
    }

    @BeforeEach
    void neufs() {
        cles = new GererLesCles(service, new RegistreDesClesEnMemoire(), Clock.systemUTC(), UUID::randomUUID);
        sels = new SelsAuCoffre(new SelsAuCoffre.Dependances(service, new SelsEnveloppesEnMemoire(), cles,
                new SecureRandom()), Clock.systemUTC());
    }

    @AfterAll
    void arreter() throws Exception {
        if (coffre != null) {
            coffre.close();
        }
    }

    @Override
    protected SelsDePseudonymisation sels() {
        return sels;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-SELBAO" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("la clé maîtresse pivote : le sel se relit; il se renouvelle; la clé détruite, il est illisible")
    void cycleDeVieAuCoffre() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        ContexteAutorisation exploitation = new ContexteAutorisation("exploitation", ici, Set.of(),
                Set.of(Role.ROLE_TS_SUPER_ADMIN));
        SelDePseudonymisation premier = sels.courant(ici);

        cles.pivoter(exploitation, ici, "Rotation annuelle");
        assertThat(sels.courant(ici)).as("enveloppé par l'ancienne version, toujours lisible").isEqualTo(premier);

        sels.renouveler(exploitation, ici, "Nouvelle phase d'évaluation");
        assertThat(sels.courant(ici).version()).isEqualTo(2);

        cles.effacer(ici, "exploitation");
        assertThatThrownBy(() -> sels.courant(ici)).isInstanceOf(CleDetruite.class);
    }
}
