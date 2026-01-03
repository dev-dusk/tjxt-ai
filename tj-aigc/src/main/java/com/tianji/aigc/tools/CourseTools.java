package com.tianji.aigc.tools;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import com.tianji.api.client.course.CourseClient;
import com.tianji.api.dto.course.CourseBaseInfoDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CourseTools {

    private final CourseClient courseClient;
    private static final String FIELD_NAME_FORMAT = "{}_{}";

    /**
     * 根据课程id查询课程信息
     */
    @Tool(description = Constant.Tools.QUERY_COURSE_BY_ID)
    public CourseInfo queryCourseInfoById(@ToolParam(description = Constant.ToolParams.COURSE_ID) Long courseId,
                                          ToolContext toolContext) {
        CourseBaseInfoDTO courseBaseInfoDTO = courseClient.baseInfo(courseId, true);
        String field = StrUtil.format(FIELD_NAME_FORMAT, StrUtil.lowerFirst(CourseInfo.class.getName()), courseBaseInfoDTO.getId());
        Object requestObj = toolContext.getContext().get(Constant.REQUEST_ID);
        String request = Convert.toStr(requestObj);
        CourseInfo courseInfo = CourseInfo.of(courseBaseInfoDTO);
        ToolResultHolder.put(request, field, courseInfo);
        return courseInfo;
    }




}
