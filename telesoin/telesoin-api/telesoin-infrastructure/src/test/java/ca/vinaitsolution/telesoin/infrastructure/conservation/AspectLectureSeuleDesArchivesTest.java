package ca.vinaitsolution.telesoin.infrastructure.conservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.conservation.GardeDesDossiersArchives;
import ca.vinaitsolution.telesoin.application.conservation.ActesSurUnDossierDEssai;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchiveEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.journal.AspectJournalisation;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/**
 * Devis 16.19 (ADR-0092) — l'aspect applique la lecture seule des dossiers archivés à tout cas d'utilisation
 * journalisé qui désigne un usager : une écriture est refusée, une lecture passe, un autre dossier aussi.
 */
@DisplayName("Lecture seule des dossiers archivés, appliquée par aspect (ADR-0092)")
class AspectLectureSeuleDesArchivesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager ARCHIVE = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantUsager COURANT = new IdentifiantUsager(UUID.randomUUID());
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.essai", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));

    private final ActesSurUnDossierDEssai actes = gardes(new ActesSurUnDossierDEssai());

    private static ActesSurUnDossierDEssai gardes(ActesSurUnDossierDEssai cible) {
        AspectJProxyFactory fabrique = new AspectJProxyFactory(cible);
        fabrique.setProxyTargetClass(true);
        fabrique.addAspect(new AspectLectureSeuleDesArchives(new GardeDesDossiersArchives(new DossiersEnLectureSeule() {
            @Override
            public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
                return etablissement.equals(ICI) && usager.equals(ARCHIVE);
            }

            @Override
            public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
                return Set.of(ARCHIVE);
            }
        })));
        return fabrique.getProxy();
    }

    @Test
    @DisplayName("une écriture au dossier archivé est refusée par l'exception métier typée")
    void ecritureRefusee() {
        assertThatThrownBy(() -> actes.deposer(CONTEXTE, ARCHIVE)).isInstanceOf(DossierArchiveEnLectureSeule.class);
        assertThatThrownBy(() -> actes.deuxUsagers(CONTEXTE, ARCHIVE, COURANT, CONTEXTE))
                .isInstanceOf(DossierArchiveEnLectureSeule.class);
    }

    @Test
    @DisplayName("une lecture du dossier archivé, et toute écriture à un dossier courant, passent")
    void permis() {
        assertThat(actes.consulter(CONTEXTE, ARCHIVE)).isEqualTo("lu");
        assertThat(actes.deposer(CONTEXTE, COURANT)).isEqualTo("déposée");
        assertThat(actes.deuxUsagers(CONTEXTE, COURANT, ARCHIVE, CONTEXTE)).isEqualTo("deux");
        assertThat(actes.deposer(new ContexteAutorisation("ailleurs", IdentifiantEtablissement.abitibiTemiscamingue(),
                Set.of(), Set.of()), ARCHIVE)).isEqualTo("déposée");
    }

    @Test
    @DisplayName("sans usager ou sans contexte désigné, rien à garder; hors de @Journalise, rien n'est intercepté")
    void horsDeLaGarde() {
        assertThat(actes.sansUsager(CONTEXTE, "Tremblay")).isEqualTo("Tremblay");
        assertThat(actes.sansContexte(ARCHIVE)).isEqualTo("sans contexte");
        assertThat(actes.nonJournalise(CONTEXTE, ARCHIVE)).isEqualTo("hors garde");
    }

    @Test
    @DisplayName("la garde s'exerce sous la journalisation : un refus reste consigné au journal")
    void precedence() {
        int garde = AspectLectureSeuleDesArchives.class.getAnnotation(Order.class).value();
        int journal = AspectJournalisation.class.getAnnotation(Order.class).value();
        assertThat(garde).isEqualTo(Ordered.LOWEST_PRECEDENCE);
        assertThat(journal).isLessThan(garde);
    }
}
