package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.List;

/** Registre des clés en mémoire, fidèle au dépôt JDBC : en ajout seul, dans l'ordre (ADR-0060). */
public class RegistreDesClesEnMemoire implements RegistreDesCles {

    private final List<EvenementDeCle> evenements = new ArrayList<>();

    @Override
    public void consigner(EvenementDeCle evenement) {
        evenements.add(evenement);
    }

    @Override
    public List<EvenementDeCle> historique(IdentifiantEtablissement etablissement) {
        return evenements.stream().filter(evenement -> evenement.etablissement().equals(etablissement)).toList();
    }
}
