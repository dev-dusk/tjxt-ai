package com.tianji.aigc.service;


import com.tianji.aigc.domain.vo.MessageVO;
import com.tianji.aigc.domain.vo.SessionVO;

import java.util.List;

public interface ChatSessionService {

    /**
     * 创建会话session
     *
     * @param num 热门问题的数量
     * @return 会话信息
     */
    SessionVO createSession(Integer num);


    /**
     * 获取热门会话
     * @param num
     * @return
     */
    List<SessionVO.Example> hotExamples(Integer num);

    /**
     * 查询单个历史对话详情
     * @param sessionId
     * @return
     */
    List<MessageVO> queryBySessionId(String sessionId);
}
