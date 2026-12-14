package ca.vinaitsolution.telesoin.infrastructure.communication;

import java.util.List;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Le relais SMTP que les suites de contrat donnent aux adaptateurs de courriel (US-651) : un relais d'essai en
 * mémoire, ou Mailpit, la boîte de la démonstration. Même lecture dans les deux cas — ce qui est arrivé, et à qui —,
 * pour que le même contrat se joue contre l'un et l'autre.
 */
public interface BoiteDEssai {

    /** Le relais à donner à l'adaptateur. */
    JavaMailSender relais();

    /** Fait tomber le relais en panne : la prochaine remise échoue. */
    void tomberEnPanne();

    /** Chaque message arrivé : son sujet, un saut de ligne, son texte. */
    List<String> textes();

    /** Le destinataire de chaque message arrivé, dans l'ordre. */
    List<String> destinataires();
}
