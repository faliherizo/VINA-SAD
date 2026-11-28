package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le registre répond à la question de l'inscription par sa propre lecture cloisonnée : une fiche lue
 * dans l'établissement du contexte, et seulement là (C-2026-006).
 */
@DisplayName("Inscription d'un usager lue au registre (C-2026-006)")
class InscriptionAuRegistreTest {

    private static final IdentifiantEtablissement A = new IdentifiantEtablissement("ETAB-A");
    private static final IdentifiantEtablissement B = new IdentifiantEtablissement("ETAB-B");
    private static final Usager USAGER_DE_A = Usager.inscrire(A,
            new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean",
                    LocalDate.of(1950, 1, 1), null, null),
            SourceUsager.SAISIE_MANUELLE, Instant.parse("2026-08-01T09:00:00Z"), "adm.gagnon");

    private final DepotUsagers registre = new RegistreDeA();

    @Test
    @DisplayName("une fiche dans l'établissement de la session : inscrit")
    void inscritDansLEtablissement() {
        assertThat(registre.estInscrit(ContexteAutorisation.systeme(A), USAGER_DE_A.identifiant())).isTrue();
    }

    @Test
    @DisplayName("la fiche d'un autre établissement : non inscrit")
    void ficheDUnAutreEtablissement() {
        assertThat(registre.estInscrit(ContexteAutorisation.systeme(B), USAGER_DE_A.identifiant())).isFalse();
    }

    /** Registre réduit à la lecture cloisonnée, seule méthode que la question de l'inscription emprunte. */
    private static final class RegistreDeA implements DepotUsagers {

        @Override
        public void enregistrer(Usager usager) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Usager> parIdentifiant(ContexteAutorisation contexte, IdentifiantUsager identifiant) {
            return Optional.of(USAGER_DE_A)
                    .filter(usager -> usager.identifiant().equals(identifiant))
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()));
        }

        @Override
        public Optional<Usager> parNam(ContexteAutorisation contexte, NumeroAssuranceMaladie nam) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination,
                                       Restriction restriction) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Usager> parIdentifiants(ContexteAutorisation contexte,
                                            Collection<IdentifiantUsager> identifiants) {
            throw new UnsupportedOperationException();
        }
    }
}
