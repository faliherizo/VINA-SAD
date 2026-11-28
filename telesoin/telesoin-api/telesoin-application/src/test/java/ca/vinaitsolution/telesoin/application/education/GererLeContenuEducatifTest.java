package ca.vinaitsolution.telesoin.application.education;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerHorsDeLEtablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Bibliothèque de fiches éducatives et remises aux usagers.
 *
 * <p>Une fiche remise se relit dans la version <strong>qui a été remise</strong>, non dans la
 * version courante. Sans cela, une consigne révisée changerait rétroactivement ce qu'on a demandé à
 * quelqu'un — et l'usager qui a suivi l'ancienne verrait, dans son dossier, une instruction qu'il
 * n'a jamais reçue.
 *
 * <p>Le texte voyage avec la liste, et non derrière un second appel : c'est hors connexion qu'on
 * relit une consigne, et la bibliothèque est réservée à ceux qui publient.
 */
@DisplayName("Contenu éducatif")
class GererLeContenuEducatifTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Education education;
    private DepotsEnMemoire.Consentements consentements;
    private GererLeContenuEducatif gerer;

    @BeforeEach
    void preparer() {
        education = new DepotsEnMemoire.Education();
        consentements = new DepotsEnMemoire.Consentements();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        // C-2026-006 : l'usager n'est inscrit que dans la Capitale-Nationale.
        gerer = new GererLeContenuEducatif(education, PorteesDEssai.duDossier(consentements,
                (contexte, usager) -> contexte.etablissement().equals(CAPITALE) && usager.equals(USAGER), horloge),
                horloge);
    }

    private ContexteAutorisation contexte(String identifiant, Role... roles) {
        return new ContexteAutorisation(identifiant, CAPITALE, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation pilote() {
        return contexte("pilote.clinique", Role.ROLE_TS_PILOTAGE);
    }

    private ContexteAutorisation intervenante() {
        return contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);
    }

    private ContexteAutorisation usagerLuiMeme() {
        return contexte(USAGER.toString(), Role.ROLE_TS_USAGER);
    }

    private int publier(String titre, String contenu) {
        return gerer.publier(pilote(), new GererLeContenuEducatif.CommandePublication(
                "MPOC-SOUFFLE", titre, "Comment gérer un essoufflement", contenu, "fr-CA"));
    }

    @Nested
    @DisplayName("Publication")
    class Publication {

        @Test
        @DisplayName("une fiche se publie et rejoint la bibliothèque")
        void publierUneFiche() {
            publier("Gérer son souffle", "Asseyez-vous, penchez-vous légèrement en avant.");

            assertThat(gerer.bibliotheque(pilote(), Pagination.premiere()).elements())
                    .singleElement().satisfies(vue -> {
                        assertThat(vue.code()).isEqualTo("MPOC-SOUFFLE");
                        assertThat(vue.numeroVersion()).isEqualTo(1);
                        assertThat(vue.titre()).isEqualTo("Gérer son souffle");
                        assertThat(vue.langue()).isEqualTo("fr-CA");
                        assertThat(vue.publieePar()).isEqualTo("pilote.clinique");
                    });
        }

        @Test
        @DisplayName("republier crée une version, et la bibliothèque ne montre que la courante")
        void versionsSuccessives() {
            publier("Première rédaction", "Texte initial.");
            int seconde = publier("Rédaction révisée", "Texte revu.");

            assertThat(seconde).isEqualTo(2);
            assertThat(gerer.bibliotheque(pilote(), Pagination.premiere()).elements())
                    .singleElement()
                    .satisfies(vue -> assertThat(vue.titre()).isEqualTo("Rédaction révisée"));
        }
    }

    @Nested
    @DisplayName("Remise à l'usager")
    class Remise {

        @Test
        @DisplayName("une version retirée de la bibliothèque laisse la remise lisible et le dit")
        void versionRetiree() {
            publier("Gérer son souffle", "Asseyez-vous, penchez-vous légèrement en avant.");
            gerer.remettre(intervenante(), USAGER, "MPOC-SOUFFLE");
            // Retrait de la version remise : la remise demeure au dossier de l'usager.
            education.fiches.clear();

            assertThat(gerer.mesFiches(usagerLuiMeme(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.titre()).isEqualTo("MPOC-SOUFFLE");
                        assertThat(vue.resume()).isNull();
                        assertThat(vue.contenu()).contains("n'est plus disponible")
                                .contains("Votre équipe peut vous le redonner");
                    });
        }

        @Test
        @DisplayName("une fiche remise porte son texte, lisible par l'usager")
        void remettreEtLire() {
            /*
             * Le texte manquait, et l'oubli se voyait mal : la liste montrait un titre, et aucune
             * route ne permettait d'en lire davantage. La plateforme remettait des fiches que
             * personne ne pouvait lire.
             */
            publier("Gérer son souffle", "Asseyez-vous, penchez-vous légèrement en avant.");

            String identifiant = gerer.remettre(intervenante(), USAGER, "MPOC-SOUFFLE");

            assertThat(gerer.mesFiches(usagerLuiMeme(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.identifiant()).isEqualTo(identifiant);
                        assertThat(vue.titre()).isEqualTo("Gérer son souffle");
                        assertThat(vue.contenu())
                                .isEqualTo("Asseyez-vous, penchez-vous légèrement en avant.");
                        assertThat(vue.lueA()).isNull();
                    });
        }

        @Test
        @DisplayName("une remise se relit dans la version remise, non dans la version courante")
        void versionFigeeALaRemise() {
            /*
             * Sans cela, une consigne révisée changerait rétroactivement ce qu'on a demandé à
             * quelqu'un — et l'usager verrait, dans son dossier, une instruction qu'il n'a jamais
             * reçue.
             */
            publier("Première rédaction", "Texte initial.");
            gerer.remettre(intervenante(), USAGER, "MPOC-SOUFFLE");
            publier("Rédaction révisée", "Texte revu.");

            assertThat(gerer.mesFiches(usagerLuiMeme(), USAGER)).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.numeroVersion()).isEqualTo(1);
                        assertThat(vue.titre()).isEqualTo("Première rédaction");
                        assertThat(vue.contenu()).isEqualTo("Texte initial.");
                    });
        }

        @Test
        @DisplayName("ne se remet pas à un usager qui n'est pas inscrit dans l'établissement (C-2026-006)")
        void usagerHorsDeLEtablissement() {
            publier("Gérer son souffle", "Texte.");
            ContexteAutorisation dAilleurs = new ContexteAutorisation("inf.abitibi",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));

            assertThatThrownBy(() -> gerer.remettre(dAilleurs, USAGER, "MPOC-SOUFFLE"))
                    .isInstanceOf(UsagerHorsDeLEtablissement.class);
            assertThat(education.remises).as("aucune ligne orpheline").isEmpty();
        }

        @Test
        @DisplayName("une fiche inconnue ne se remet pas")
        void ficheInconnue() {
            assertThatThrownBy(() -> gerer.remettre(intervenante(), USAGER, "INEXISTANTE"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("marquer lue horodate la lecture")
        void marquerLue() {
            publier("Gérer son souffle", "Texte.");
            String identifiant = gerer.remettre(intervenante(), USAGER, "MPOC-SOUFFLE");

            gerer.marquerLue(usagerLuiMeme(), identifiant);

            assertThat(gerer.mesFiches(usagerLuiMeme(), USAGER)).singleElement()
                    .satisfies(vue -> assertThat(vue.lueA()).isEqualTo(MAINTENANT));
        }

        @Test
        @DisplayName("une remise inconnue est introuvable")
        void remiseInconnue() {
            assertThatThrownBy(() -> gerer.marquerLue(usagerLuiMeme(),
                    UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("un proche consentant lit les fiches ; sans consentement, il est refusé")
        void leProcheAidant() {
            publier("Gérer son souffle", "Texte.");
            gerer.remettre(intervenante(), USAGER, "MPOC-SOUFFLE");
            ContexteAutorisation proche = contexte("proche.1", Role.ROLE_TS_PROCHE);

            assertThatThrownBy(() -> gerer.mesFiches(proche, USAGER))
                    .isInstanceOf(AccesRefuse.class);

            consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                    new Consentement.Beneficiaire("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                            new PorteeConsentement(true, false, false)),
                    MAINTENANT.minus(Duration.ofDays(1)), "inf.tremblay"));

            assertThat(gerer.mesFiches(proche, USAGER)).hasSize(1);
        }
    }

    @Nested
    @DisplayName("Habilitations")
    class Habilitations {

        @Test
        @DisplayName("seul le pilotage publie ; l'intervenante remet")
        void ecriture() {
            assertThatThrownBy(() -> gerer.publier(intervenante(),
                    new GererLeContenuEducatif.CommandePublication("X", "T", "R", "C", "fr-CA")))
                    .isInstanceOf(AccesRefuse.class);

            publier("Gérer son souffle", "Texte.");
            assertThat(gerer.remettre(intervenante(), USAGER, "MPOC-SOUFFLE")).isNotBlank();
        }

        @Test
        @DisplayName("la bibliothèque est réservée à ceux qui publient et qui remettent")
        void bibliothequeReservee() {
            publier("Gérer son souffle", "Texte.");

            assertThat(gerer.bibliotheque(intervenante(), Pagination.premiere()).elements())
                    .hasSize(1);
            assertThatThrownBy(() -> gerer.bibliotheque(usagerLuiMeme(), Pagination.premiere()))
                    .as("l'usager lit ce qu'on lui a remis, non le catalogue complet")
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans aucun rôle, rien n'est lisible")
        void sansRole() {
            publier("Gérer son souffle", "Texte.");
            ContexteAutorisation sansDroit = contexte("curieux");

            assertThatThrownBy(() -> gerer.mesFiches(sansDroit, USAGER))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.bibliotheque(sansDroit, Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
