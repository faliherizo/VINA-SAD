package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DYN-04 — retirer le second facteur d'autrui et lire ses questions de récupération décident par la
 * permission « identite.comptes.gerer » pour un établissement, et par le rôle codé pour
 * l'exploitation, qui n'a pas de rôle d'établissement (ADR-0007).
 *
 * <p>Les dépôts sont vides : passer la vérification d'accès conduit au refus métier suivant
 * (« aucun facteur », « aucune question »), ce qui distingue les deux issues sans rien d'autre.
 */
@DisplayName("Administration des comptes par permission (DYN-04)")
class AdministrationDesComptesParPermissionTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final String GERER = "identite.comptes.gerer";

    private final GererLeSecondFacteur facteurs = new GererLeSecondFacteur(new DepotSecondsFacteurs() {
        @Override
        public Optional<SecondFacteur> parCompte(String identifiantCompte) {
            return Optional.empty();
        }

        @Override
        public void enregistrer(SecondFacteur facteur) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void retirer(String identifiantCompte) {
            throw new UnsupportedOperationException();
        }
    }, null, null, null, Clock.systemUTC());

    private final GererLesQuestionsDeRecuperation questions = new GererLesQuestionsDeRecuperation(
            new DepotQuestionsDeRecuperation() {
                @Override
                public Optional<QuestionsDeRecuperation> parCompte(String identifiantCompte) {
                    return Optional.empty();
                }

                @Override
                public void enregistrer(QuestionsDeRecuperation aEnregistrer) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public void retirer(String identifiantCompte) {
                    throw new UnsupportedOperationException();
                }
            }, null, Clock.systemUTC());

    private static ContexteAutorisation personne(Role role, Set<String> permissions) {
        ContexteAutorisation contexte = new ContexteAutorisation("qui", CAPITALE, Set.of(), Set.of(role));
        return permissions == null ? contexte : contexte.avecPermissions(permissions);
    }

    private void accorde(ContexteAutorisation contexte) {
        assertThatThrownBy(() -> facteurs.retirerPourAutrui(contexte, "inf.roy"))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("Aucun second facteur");
        assertThatThrownBy(() -> questions.enoncesPour(contexte, "inf.roy"))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("n'a pas rédigé");
        assertThatThrownBy(() -> questions.verifier(contexte, "inf.roy", List.of()))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("n'a pas rédigé");
    }

    private void refuse(ContexteAutorisation contexte) {
        assertThatThrownBy(() -> facteurs.retirerPourAutrui(contexte, "inf.roy"))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining(GERER);
        assertThatThrownBy(() -> questions.enoncesPour(contexte, "inf.roy"))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining(GERER);
    }

    @Test
    @DisplayName("l'exploitation, l'administration et un rôle personnalisé qui porte la permission y accèdent")
    void accordes() {
        accorde(personne(Role.ROLE_TS_SUPER_ADMIN, null));
        accorde(personne(Role.ROLE_TS_ADMINISTRATION, null));
        accorde(personne(Role.ROLE_TS_PARC, Set.of(GERER)));
    }

    @Test
    @DisplayName("sans la permission, ni le rôle codé de l'administration, l'accès est refusé")
    void refuses() {
        refuse(personne(Role.ROLE_TS_INTERVENANT, null));
        refuse(personne(Role.ROLE_TS_ADMINISTRATION, Set.of()));
    }
}
