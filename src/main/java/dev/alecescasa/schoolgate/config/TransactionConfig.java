package dev.alecescasa.schoolgate.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Sets the order of the transaction proxy so it always wraps the audit aspect.
 *
 * <p>Several proxies can wrap one method. A lower order number runs further outside:
 * <pre>
 *   transaction (order 0)  ->  audit aspect (order 10)  ->  the service method
 * </pre>
 * By default both would have the same (lowest) priority and their order would be undefined.
 */
@Configuration
@EnableTransactionManagement(order = TransactionConfig.TRANSACTION_ORDER, proxyTargetClass = true)
public class TransactionConfig {

    public static final int TRANSACTION_ORDER = 0;
    public static final int AUDIT_ORDER = 10;
}
