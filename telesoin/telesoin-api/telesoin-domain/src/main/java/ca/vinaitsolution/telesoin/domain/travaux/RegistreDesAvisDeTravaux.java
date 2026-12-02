package ca.vinaitsolution.telesoin.domain.travaux;

import java.util.List;
import java.util.UUID;

/** Port du registre des avis de travaux (ADR-0187) : en ajout seul, comme toute preuve. */
public interface RegistreDesAvisDeTravaux {

    void consigner(List<AvisDeTravaux> avis);

    /** Les avis d'une fenêtre, dans l'ordre de leur envoi. */
    List<AvisDeTravaux> de(UUID fenetre);
}
