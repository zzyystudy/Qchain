package com.zxyy.product.controller.admin;


import com.zxyy.common.constant.MessageConstant;
import com.zxyy.common.result.Result;
import com.zxyy.product.exception.AliOssException;
import com.zxyy.product.utiil.AliOssUtil;
import com.zxyy.product.utiil.MagickUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;


import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/admin/common/upload")
@Tag(name = "通用接口")
@Slf4j
public class CommonController {
    //将对象存储的工具类诸如进来
    @Autowired
    private AliOssUtil aliOssUtil;

    //控制图片接口请求并发 信号量
    private final Semaphore uploadPermits = new Semaphore(2);

    /**
     * 这个MultipartFile要上传的文件大了 传不上 前端应该进行一次压缩
     * 后端这里 统一压缩为webp格式 上传
     * @param file
     * @return
     */
    @PostMapping
    @Operation(summary = "上传图片到oss")
    public Result<String> upload(MultipartFile file){
        log.info("文件上传：{}", file);
        try {
            if (!uploadPermits.tryAcquire(500, TimeUnit.MILLISECONDS)){
                //获取信号量失败 超时失败 返回失败
                return Result.error("图片上传繁忙，请稍后重试");
            }
        } catch (InterruptedException e) {
            //这个异常是指线程在等待的时候 被打断了
            //没有代码会打断 不会走到这里
            return Result.error("等待图片上传名额时被中断");
        }


        // 生成缩略图（使用 try-with-resources）
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            MagickUtil.processImage(new ByteArrayInputStream(file.getBytes()), "q", "w", "h", baos, "webp");
            byte[] thumbBytes = baos.toByteArray();
            //这里将文件名称用uuid代替
            String fileName = UUID.randomUUID().toString()+".webp";
            String url = aliOssUtil.upload(thumbBytes, fileName);
            return Result.success(url);
        } catch (IOException e) {
            throw new AliOssException(MessageConstant.ALIOSS_ERROR);
        }
    }
}
