package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** L'identifiant qu'un système source donne à une personne, à porter à sa fiche (ADR-0065, ADR-0111). */
record IdentifiantDeLIndex(ValeurDeReferentiel systeme, String valeur, String auteur, Instant instant) {

    /** Porte l'identifiant à la fiche, ou remplace celui du même système; l'historique le dit. */
    void porter(DepotFichesUsager fiches, ContexteAutorisation contexte, IdentifiantUsager usager) {
        FicheUsager fiche = fiches.deLUsager(contexte, usager)
                .orElseGet(() -> FicheUsager.vierge(usager, contexte.etablissement()));
        ContenuDeLaFiche contenu = fiche.contenu();
        List<IdentifiantSource> identifiants = new ArrayList<>(contenu.identifiantsSources().stream()
                .filter(identifiant -> !identifiant.systeme().equals(systeme.id())).toList());
        identifiants.add(new IdentifiantSource(systeme.id(), valeur));
        ContenuDeLaFiche nouveau = new ContenuDeLaFiche(contenu.numeroDeDossier(), contenu.langue(),
                contenu.preferences(), contenu.adresses(), contenu.personnesRessources(), identifiants);
        fiche.reviser(fiche.version(), nouveau, identifiant -> identifiant.equals(systeme.id())
                ? systeme.libelles().francais() : identifiant.valeur().toString(), auteur, instant)
                .ifPresent(fiches::enregistrer);
    }
}
