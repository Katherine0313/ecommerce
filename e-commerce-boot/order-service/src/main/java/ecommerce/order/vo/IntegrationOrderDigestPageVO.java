package ecommerce.order.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class IntegrationOrderDigestPageVO {

    private List<IntegrationOrderDigestVO> list;
    private Long nextId;
    private Boolean hasMore;
}
