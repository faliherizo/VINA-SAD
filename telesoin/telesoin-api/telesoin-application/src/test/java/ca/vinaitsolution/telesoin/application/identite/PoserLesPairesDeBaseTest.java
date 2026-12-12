package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.IncompatibilitesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RolesEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleInvalide;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("US-627 — paires de base de la séparation des tâches, posées à l'inscription (critère 18.8, ADR-0237)")
class PoserLesPairesDeBaseTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");
    private static final String ROLES = "identite.roles.administrer";
    private static final String EXTRAIRE = "rapports.donnees.extraire";
    private static final String COMPTES = "identite.comptes.gerer";
    private static final String CONSIGNER = "dossier-sante.dossier.consigner";

    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(
            List.of(DescripteurDeModule.declarer("identite", "1", Set.of(), Set.of("identite"), true)
                            .avecPermissions("roles.administrer", "comptes.gerer"),
                    DescripteurDeModule.declarer("rapports", "1", Set.of(), Set.of("rapport"), false)
                            .avecPermissions("donnees.extraire"),
                    DescripteurDeModule.declarer("dossier-sante", "1", Set.of(), Set.of("sante"), false)
                            .avecPermissions("dossier.consigner"))));

    private static final List<Paire> PAIRES = List.of(new Paire(EXTRAIRE, ROLES, "Qui compose n'extrait pas"),
            new Paire(COMPTES, CONSIGNER, "Qui gère les comptes n'écrit pas au dossier"));

    private final IncompatibilitesEnMemoire incompatibilites = new IncompatibilitesEnMemoire();
    private final AtomicLong compteur = new AtomicLong();

    private PoserLesPairesDeBase poseur(List<ModeleDeRole> modeles) {
        ChargementDesRoles roles = new ChargementDesRoles(modeles, new RolesEnMemoire(),
                () -> new UUID(9, compteur.incrementAndGet()), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        return new PoserLesPairesDeBase(roles, incompatibilites, CATALOGUE, PAIRES,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private static List<ModeleDeRole> rolesSepares() {
        return List.of(ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, ROLES, COMPTES),
                ModeleDeRole.de(Role.ROLE_TS_PILOTAGE, "Pilotage", true, EXTRAIRE),
                ModeleDeRole.de(Role.ROLE_TS_INTERVENANT, "Intervenant", true, CONSIGNER));
    }

    @Test
    @DisplayName("chaque paire est déclarée, rangée, motivée et signée « plateforme » à l'instant de l'inscription")
    void declare() {
        poseur(rolesSepares()).poser(GIM);

        assertThat(incompatibilites.enVigueur(GIM)).extracting(IncompatibiliteDePermissions::premiere,
                        IncompatibiliteDePermissions::seconde, IncompatibiliteDePermissions::motif)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple(ROLES, EXTRAIRE,
                                "Qui compose n'extrait pas"),
                        org.assertj.core.groups.Tuple.tuple(CONSIGNER, COMPTES,
                                "Qui gère les comptes n'écrit pas au dossier"));
        assertThat(incompatibilites.enVigueur(GIM)).extracting(IncompatibiliteDePermissions::declaration)
                .containsOnly(SignatureDeVersion.plateforme(MAINTENANT));
        assertThat(incompatibilites.enVigueur(new IdentifiantEtablissement("SQ-BSL"))).as("un seul établissement")
                .isEmpty();
    }

    @Test
    @DisplayName("posées deux fois, les paires ne sont pas redéclarées : une paire en vigueur reste seule")
    void idempotent() {
        PoserLesPairesDeBase poseur = poseur(rolesSepares());
        poseur.poser(GIM);
        poseur.poser(GIM);

        assertThat(incompatibilites.enVigueur(GIM)).hasSize(2);
    }

    @Test
    @DisplayName("une paire qu'un rôle de départ réunirait est refusée comme toute déclaration, sans rien écrire")
    void roleQuiReunit() {
        List<ModeleDeRole> fautifs = List.of(
                ModeleDeRole.de(Role.ROLE_TS_ADMINISTRATION, "Administration", true, ROLES, EXTRAIRE));

        assertThatThrownBy(() -> poseur(fautifs).poser(GIM)).isInstanceOf(RoleInvalide.class);
        assertThat(incompatibilites.enVigueur(GIM)).isEmpty();
    }
}
