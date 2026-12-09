package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les auteurs d'un fil se lisent par leur nom : celui du profil, sinon du compte, sinon de la fiche
 * de l'usager — et, faute de mieux, ils ne sont pas nommés du tout plutôt que mal.
 */
@DisplayName("Noms des auteurs de messages")
class NomsDesAuteursParLesDepotsTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("CIUSSS-CAPITALE");
    private static final IdentifiantEtablissement ESTRIE = new IdentifiantEtablissement("CIUSSS-ESTRIE");
    private static final IdentifiantUsager LOUISE =
            new IdentifiantUsager(UUID.fromString("11111111-1111-4111-8111-111111111111"));
    private static final String INCONNU = "99999999-9999-4999-8999-999999999999";
    private static final Instant MAINTENANT = Instant.parse("2026-12-09T14:00:00Z");
    private static final ContexteAutorisation LECTEUR = new ContexteAutorisation("inf.tremblay", CAPITALE,
            Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));

    private final FormulairesEnrichisEnMemoire.Profils profils = new FormulairesEnrichisEnMemoire.Profils();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final NomsDesAuteurs noms = new NomsDesAuteursParLesDepots(profils, comptes, usagers);

    @BeforeEach
    void preparer() {
        comptes.avec(compte("inf.tremblay", null, CAPITALE, "Inf. Tremblay"))
                .avec(compte("dr.gagnon", "dr.gagnon", CAPITALE, "Docteur Gagnon"))
                .avec(compte("proche.demonstration", "proche-0042", CAPITALE, "Paul Proche"))
                .avec(compte("inf.estrie", "inf.estrie", ESTRIE, "Infirmière de l'Estrie"));
        profils.enregistrer(ProfilUtilisateur.reconstituer("inf.tremblay", CAPITALE, "Marie Tremblay",
                null, null, null, MAINTENANT));
        profils.enregistrer(ProfilUtilisateur.parDefaut("dr.gagnon", CAPITALE));
        usagers.enregistrer(Usager.reconstituer(LOUISE, CAPITALE,
                new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay", "Louise",
                        LocalDate.of(1948, 3, 12), "418-555-0148", null),
                SourceUsager.DOSSIER_CLINIQUE, MAINTENANT, "agent.inscription", null));
    }

    private static CompteUtilisateur compte(String identifiant, String identifiantMetier,
                                            IdentifiantEtablissement etablissement, String nom) {
        return CompteUtilisateur.reconstituer(identifiant, identifiantMetier, etablissement, nom,
                Set.of(Role.ROLE_TS_INTERVENANT), MAINTENANT,
                new CompteUtilisateur.EtatPersiste("empreinte", true, 0, null, null, false));
    }

    @Test
    @DisplayName("le nom choisi au profil prime sur celui du compte")
    void profilDAbord() {
        assertThat(noms.nommer(LECTEUR, Set.of("inf.tremblay"))).isEqualTo(Map.of("inf.tremblay", "Marie Tremblay"));
    }

    @Test
    @DisplayName("un profil jamais renseigné ne masque pas le nom du compte")
    void profilVierge() {
        assertThat(noms.nommer(LECTEUR, Set.of("dr.gagnon"))).isEqualTo(Map.of("dr.gagnon", "Docteur Gagnon"));
    }

    @Test
    @DisplayName("la session porte l'identifiant métier du compte : il nomme aussi")
    void identifiantMetier() {
        assertThat(noms.nommer(LECTEUR, Set.of("proche-0042"))).isEqualTo(Map.of("proche-0042", "Paul Proche"));
    }

    @Test
    @DisplayName("l'usager qui écrit sous l'identifiant de son dossier se lit par le nom de sa fiche")
    void usager() {
        assertThat(noms.nommer(LECTEUR, Set.of(LOUISE.toString())))
                .isEqualTo(Map.of(LOUISE.toString(), "Tremblay, Louise"));
    }

    @Test
    @DisplayName("un auteur inconnu, ou d'un autre établissement, n'est pas nommé")
    void inconnus() {
        assertThat(noms.nommer(LECTEUR, Set.of("inf.estrie", "personne", INCONNU))).isEmpty();
    }

    @Test
    @DisplayName("un dépôt qui rend deux fois la même personne ne fait pas échouer le fil : le premier nom vaut")
    void doublons() {
        DepotProfils profilsEnDouble = new DepotProfils() {
            @Override
            public void enregistrer(ProfilUtilisateur profil) {
                profils.enregistrer(profil);
            }

            @Override
            public Optional<ProfilUtilisateur> parIdentifiant(String identifiant, IdentifiantEtablissement etablissement) {
                return profils.parIdentifiant(identifiant, etablissement);
            }

            @Override
            public List<ProfilUtilisateur> parIdentifiants(Collection<String> identifiants,
                                                           IdentifiantEtablissement etablissement) {
                return List.of(ProfilUtilisateur.reconstituer("inf.tremblay", CAPITALE, "Marie Tremblay",
                                null, null, null, MAINTENANT),
                        ProfilUtilisateur.reconstituer("inf.tremblay", CAPITALE, "M. Tremblay",
                                null, null, null, MAINTENANT));
            }
        };
        DepotsEnMemoire.Usagers usagersEnDouble = new DepotsEnMemoire.Usagers() {
            @Override
            public List<Usager> parIdentifiants(ContexteAutorisation contexte, Collection<IdentifiantUsager> ids) {
                List<Usager> trouves = usagers.parIdentifiants(contexte, ids);
                return List.of(trouves.get(0), trouves.get(0));
            }
        };
        NomsDesAuteurs avecDoublons = new NomsDesAuteursParLesDepots(profilsEnDouble, comptes, usagersEnDouble);

        assertThat(avecDoublons.nommer(LECTEUR, Set.of("inf.tremblay", LOUISE.toString())))
                .isEqualTo(Map.of("inf.tremblay", "Marie Tremblay", LOUISE.toString(), "Tremblay, Louise"));
    }
}
