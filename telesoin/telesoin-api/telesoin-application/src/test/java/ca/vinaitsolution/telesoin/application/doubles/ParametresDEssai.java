package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Paramètres d'essai (DYN-05) : les modules « plateforme » et « identite » avec leurs paramètres
 * réels, et un historique en mémoire fidèle au port — ajout seul.
 */
public final class ParametresDEssai implements DepotParametres {

    public static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme", "journal"), true)
                    .avecParametres(java.util.stream.Stream.concat(java.util.stream.Stream.of(
                            ChampDeConfiguration.entier("journalPeriodeParDefautJours", 1, 90, 7),
                            ChampDeConfiguration.fuseau("fuseauHoraire", "America/Toronto")),
                            // Canaux des notifications (ADR-0095), comme les déclare ConfigurationModules.
                            java.util.Arrays.stream(ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification
                                    .values()).flatMap(sujet -> java.util.Arrays.stream(
                                    ca.vinaitsolution.telesoin.domain.notification.Canal.values()).map(canal ->
                                    ChampDeConfiguration.booleen(sujet.parametre(canal), sujet.diffuseParDefaut(canal)))))
                            .toArray(ChampDeConfiguration[]::new)),
            DescripteurDeModule.declarer("identite", "1", Set.of("plateforme"), Set.of("identite"), true)
                    .avecParametres(java.util.stream.Stream.concat(
                            java.util.stream.Stream.of(ChampDeConfiguration.entier("motDePasseLongueurMinimale", 12, 64, 12)),
                            ca.vinaitsolution.telesoin.application.identite.PolitiquesParParametres.champs().stream())
                            .toArray(ChampDeConfiguration[]::new))));

    private final List<String> etablissements = new ArrayList<>();
    private final List<ValeurDeParametre> valeurs = new ArrayList<>();
    private final ParametresDEtablissement parametres;

    public ParametresDEssai(Clock horloge) {
        parametres = new ParametresDEtablissement(CATALOGUE, this, horloge);
    }

    public ParametresDEssai() {
        this(Clock.fixed(Instant.parse("2027-01-15T12:00:00Z"), ZoneOffset.UTC));
    }

    public ParametresDEtablissement lecture() {
        return parametres;
    }

    /** Fixe une valeur en vigueur depuis longtemps, comme l'aurait fait l'administration. */
    public ParametresDEssai avec(IdentifiantEtablissement etablissement, String module, String cle, String valeur) {
        ajouter(etablissement, new ValeurDeParametre(new CleDeModule(module), cle, valeur, LocalDate.EPOCH, "essai",
                Instant.EPOCH));
        return this;
    }

    @Override
    public List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
        List<ValeurDeParametre> retenues = new ArrayList<>();
        for (int i = 0; i < valeurs.size(); i++) {
            if (etablissements.get(i).equals(etablissement.code()) && valeurs.get(i).module().equals(module)) {
                retenues.add(valeurs.get(i));
            }
        }
        return retenues;
    }

    @Override
    public void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur) {
        etablissements.add(etablissement.code());
        valeurs.add(valeur);
    }
}
