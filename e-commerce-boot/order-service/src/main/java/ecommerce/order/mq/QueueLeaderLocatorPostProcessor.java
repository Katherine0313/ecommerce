package ecommerce.order.mq;

import org.springframework.amqp.core.Queue;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

/**
 * 剥离队列声明里的 {@code x-queue-leader-locator} 参数，兼容本地 RabbitMQ 3.13。
 * <p>
 * 背景：Spring AMQP 自 2.1 起在每个 {@link Queue} 上默认携带
 * {@code x-queue-leader-locator=client-local}，用于把队列首领固定在应用连接的节点上。
 * 但本地 broker（RabbitMQ 3.13.7，单节点 classic 队列）在<b>新建</b> classic 队列时会拒绝该参数，
 * 返回 {@code 406 PRECONDITION_FAILED - invalid arg 'x-queue-leader-locator' ... of queue type
 * rabbit_classic_queue}；重新声明已存在队列走等价性检查会被容忍，所以只有每次启动都新建的
 * 匿名队列（ws 广播的 {@code spring.gen-*}）命中，最终表现为
 * {@code FatalListenerStartupException: Mismatched queues} 导致应用启动失败。
 * <p>
 * 单节点 broker 不需要首领定位，统一置空即可。这也覆盖将来新增的队列，避免重蹈覆辙。
 * 官方恢复旧行为的方式即 {@link Queue#setLeaderLocator(String)} 传 {@code null}。
 */
@Component
public class QueueLeaderLocatorPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof Queue queue) {
            queue.setLeaderLocator(null);
        }
        return bean;
    }
}
