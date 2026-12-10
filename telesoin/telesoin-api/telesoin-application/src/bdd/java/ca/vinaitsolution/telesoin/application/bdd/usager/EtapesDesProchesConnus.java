package ca.vinaitsolution.telesoin.application.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.usager.ProchesConnus;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Étapes de « Les proches déjà connus proposés à l'inscription » (US-603, CE-01 à CE-05), sur doubles en mémoire. */
public class EtapesDesProchesConnus {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-09T15:00:00Z");

    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final ProchesConnus proches = new ProchesConnus(comptes);
    private List<ProchesConnus.ProchePropose> proposes;
    private RuntimeException refus;

    @Etantdonné("les comptes de l'établissement")
    public void comptes(DataTable table) {
        for (Map<String, String> ligne : table.asMaps()) {
            CompteUtilisateur compte = CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(
                    ligne.get("identifiant"), null, ICI, ligne.get("nom"), Set.of(Role.valueOf(ligne.get("rôle"))),
                    "empreinte", false), MAINTENANT);
            if ("non".equals(ligne.get("actif"))) {
                compte.desactiver();
            }
            comptes.avec(compte);
        }
    }

    @Quand("l'inscription cherche un proche par {string}")
    public void inscriptionCherche(String saisie) {
        chercher(new ContexteAutorisation("ins.roy", ICI, Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION))
                .avecPermissions(Set.of("usager.fiches.modifier")), saisie);
    }

    @Quand("le proche {string} cherche un proche par {string}")
    public void procheCherche(String proche, String saisie) {
        chercher(new ContexteAutorisation(proche, ICI, Set.of(), Set.of(Role.ROLE_TS_PROCHE)), saisie);
    }

    @Alors("les proches proposés sont {string}")
    public void proposes(String noms) {
        assertThat(proposes).extracting(ProchesConnus.ProchePropose::nom)
                .containsExactlyElementsOf(Arrays.asList(noms.split(", ")));
    }

    @Alors("aucun proche n'est proposé")
    public void aucun() {
        assertThat(proposes).isEmpty();
    }

    @Alors("la recherche est refusée")
    public void refusee() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    private void chercher(ContexteAutorisation contexte, String saisie) {
        try {
            proposes = proches.chercher(contexte, saisie);
        } catch (AccesRefuse refuse) {
            refus = refuse;
        }
    }
}
