package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import java.util.Objects;

/**
 * Comment le personnel remet l'invitation qu'il émet (US-644, ADR-0244) : les canaux du lien et du code, et la langue
 * des messages qui partent à distance.
 */
public record CommandeDeRemise(RemiseDeLInvitation remise, LangueDeLInvitation langue) {

    /** La remise d'avant US-644, et celle d'une demande qui n'en précise pas : tout à l'écran, en français. */
    public static final CommandeDeRemise EN_PERSONNE = new CommandeDeRemise(
            RemiseDeLInvitation.enMainPropre(CanalDeRemise.EN_PERSONNE), LangueDeLInvitation.FRANCAIS);

    public CommandeDeRemise {
        Objects.requireNonNull(remise);
        Objects.requireNonNull(langue);
    }
}
