package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Les appels de fil en mémoire (ADR-0182), rangés en entier à chaque geste et relus en copie. */
public class AppelsDeFilEnMemoire implements DepotAppelsDeFil {

    private final Map<UUID, AppelDeFil> appels = new LinkedHashMap<>();

    @Override
    public void enregistrer(AppelDeFil appel) {
        appels.put(appel.identifiant(), copie(appel));
    }

    @Override
    public Optional<AppelDeFil> appel(ContexteAutorisation contexte, UUID identifiant) {
        return Optional.ofNullable(appels.get(identifiant))
                .filter(appel -> appel.lancement().etablissement().equals(contexte.etablissement()))
                .map(AppelsDeFilEnMemoire::copie);
    }

    @Override
    public List<AppelDeFil> appelsVivants(ContexteAutorisation contexte, List<UUID> fils) {
        return appels.values().stream().filter(appel -> fils.contains(appel.fil()))
                .filter(appel -> appel.lancement().etablissement().equals(contexte.etablissement()))
                .filter(appel -> !appel.etat().estTerminal())
                .map(AppelsDeFilEnMemoire::copie).toList();
    }

    private static AppelDeFil copie(AppelDeFil appel) {
        return AppelDeFil.reconstituer(appel.lancement(), new AppelDeFil.Deroulement(appel.etat(), appel.debuteLe(),
                appel.termineLe(), appel.invites()));
    }
}
