package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.interfacage.ComptesAuxChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Ce qu'un changement de situation a demandé au compte de l'usager (US-645), ligne à ligne. */
public final class ComptesAuxChangementsEnMemoire implements ComptesAuxChangementsDeSituation {

    public final List<String> gestes = new ArrayList<>();

    @Override
    public void deces(ContexteAutorisation contexte, IdentifiantUsager usager, UUID changement) {
        gestes.add("décès " + usager + " " + changement);
    }

    @Override
    public void decesAnnule(ContexteAutorisation contexte, IdentifiantUsager usager, UUID changement) {
        gestes.add("décès annulé " + usager + " " + changement);
    }
}
